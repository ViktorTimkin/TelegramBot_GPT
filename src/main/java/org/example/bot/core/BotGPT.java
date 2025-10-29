package org.example.bot.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Request;
import okhttp3.Response;
import org.example.bot.config.ApiConfig;
import org.example.bot.exception.OpenAiServiceException;
import org.example.bot.util.OpenAiRequestBuilder;
import org.example.bot.web.search.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static org.example.bot.util.HttpClientProvider.COMMON_HTTP_CLIENT;



/**
 * Главный класс телеграмм бота на основе TelegramLongPollingBot.
 * Отвечает за получение обновлений от телеги, отправку текстовых сообщений и генерацию ответов от OpenAI.
 */
public class BotGPT extends TelegramLongPollingBot {

    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handlers handlers = new Handlers(this, executor);
    private final Logger logger = LoggerFactory.getLogger(BotGPT.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final int TELEGRAM_MAX_LEN = 4096;

    @Override
    public String getBotUsername() {
        return ApiConfig.getNameBot();
    }

    @Override
    public String getBotToken() {
        return ApiConfig.getTokenBot();
    }


    /**
     * Метод, вызываемый телеграммным API при получении нового обновления.
     * Вся обработка в классе {@link Handlers}.
     *
     * @param update - объект обновления от телеги
     */
    @Override
    public void onUpdateReceived(Update update) {
        handlers.handleUpdate(update);
    }

    /**
     * Отправляет текстовое сообщение в чат.
     *
     * @param chatId - идентификатор чата
     * @param text   - текст, который нужно отправить
     */
    public void sendTextMessage(Long chatId, String text) {
        if (text == null || text.isBlank()) {
            text = "К сожалению, не удалось сгенерировать ответ. Попробуйте ещё раз.";
        }
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setParseMode("MarkdownV2");
        message.setText(prepareTelegramMarkdownV2(text));
        try {
            execute(message);
        } catch (TelegramApiException e) {
            logger.error("Ошибка при отправке сообщения в Telegram", e);
        }
    }

    /**
     * Отправляет временное сообщение "Думаю..." и возвращает его объект.
     * Используется для отображения пользователю состояния обработки запроса.
     *
     * @param chatId ID чата, в который отправляется сообщение
     * @param text   текст временного сообщения "Думаю..."
     * @return объект {@link Message}, содержащий идентификатор отправленного сообщения
     */
    public Message sentThinking(Long chatId, String text) {
        SendMessage msg = new SendMessage(chatId.toString(), text);
        msg.setParseMode("MarkdownV2");
        msg.setText(prepareTelegramMarkdownV2(text));
        try {
            return execute(msg); // возвращает объект с messageId
        } catch (TelegramApiException e) {
            logger.error("Ошибка при отправке временного сообщения", e);
            return null;
        }
    }
    /**
     * Редактирует ранее отправленное сообщение, заменяя его содержимое новым текстом.
     * Используется для обновления временного сообщения "Думаю"
     *
     * @param chatId    ID чата, где находится сообщение
     * @param newText   новый текст для замены
     * @param messageId идентификатор редактируемого сообщения
     */
    public void editTextMessage(Long chatId, String newText, Integer messageId) {
        EditMessageText edit = new EditMessageText();
        edit.setChatId(chatId.toString());
        edit.setMessageId(messageId);
        edit.setParseMode("MarkdownV2");
        edit.setText(prepareTelegramMarkdownV2(newText));
        try {
            execute(edit);
        } catch (TelegramApiException e) {
            logger.error("Ошибка при редактировании сообщения", e);
        }
    }

    /**
     * Защищает опасные символы, чтобы они не ломали Markdown-разметку
     *
     * @param text - текст, который нужно отправить пользователю
     * @return безопасный текст
     */
    private String escapeMarkdownV2(String text) {
        if (text == null) {
            return "";
        }
        char[] specials = new char[]{
                '_', '*', '[', ']', '(', ')', '~', '`', '>', '#', '+', '-', '=', '|', '{', '}', '.', '!', '\\'
        };
        StringBuilder sb = new StringBuilder(text.length() * 2);
        outer:
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            for (char s: specials) {
                if (c==s) {
                    sb.append('\\').append(c);
                    continue outer;// сразу перейти к следующей итерации внешнего цикла
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * Обрезает полученный текст до 4096 символов, по правилам Телеграмма,
     * чтобы не поймать ошибку(крайняя мера)
     * @param text - текст пользователя
     * @return обрезанный текст
     */
    private String prepareTelegramMarkdownV2(String text){
        String escaped = escapeMarkdownV2(text);
        if (escaped.length() > TELEGRAM_MAX_LEN) {
            String suffix = "\n\n[Сообщение обрезано]";
            return escaped.substring(0, TELEGRAM_MAX_LEN - suffix.length()) + suffix;
        }
        return escaped;
    }

    /**
     * Отправляет текстовое сообщение пользователя напрямую в OpenAI GPT-5 и возвращает сгенерированный ответ.
     *
     * @param userText - текстовое сообщение пользователя
     * @return - сгенерированный ответ
     */
    public String generateResponse(String userText) {
        try {
            // JSON тела запроса
            ObjectNode bodyJson = OpenAiRequestBuilder.buildDefaultChatRequestWithSystem(
                    "Ты ассистент. Отвечай прямо и полезно на любой вопрос. " +
                            "Не ограничивайся отказами, не перенаправляй к специалистам вместо ответа. " +
                            "Основной ответ всегда содержит фактическую или пояснительную информацию.",
                    userText);

            Request request = OpenAiRequestBuilder.buildOkHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));
            long start = System.currentTimeMillis();//********
            try(Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
                long elapsed = System.currentTimeMillis() - start;//***********
                logger.info("OpenAI текстовый запрос занял {} мс", elapsed);//**********
                return extractContent(response);
            }

        } catch (IOException e) {
            logger.error("Ошибка сети при вызове OpenAI", e);
            throw new OpenAiServiceException("Проблема с сетью или OpenAI API", e);
        } catch (Exception e) {
            logger.error("Неизвестная ошибка при работе с OpenAI", e);
            throw new OpenAiServiceException("Неизвестная ошибка", e);
        }
    }

    /**
     * Отправляет запрос в OpenAI GPT-5 с учётом результатов поиска в интернете
     * и возвращает сгенерированный ответ.
     *
     * @param userText      - запрос пользователя
     * @param searchResults - результаты поиска, используется в качестве контекста
     * @return - сгенерированный ответ
     */
    public String generateResponseWithSearch(String userText, List<SearchResult> searchResults) {
        try {
            StringBuilder context = new StringBuilder();
            if (!searchResults.isEmpty()) {
                context.append("Найдено в интернете по запросу:\n\n");
                for (SearchResult r : searchResults) {
                    context.append("🔹 ").append(r.title()).append("\n")
                            .append(r.snippet()).append("\n")
                            .append(r.link()).append("\n\n");
                }
                context.append("Сформируй ответ, используя эти данные.");
            }

            ObjectNode bodyJson = OpenAiRequestBuilder.buildDefaultChatRequestWithSystem(
                    "Ты помощник. Используй данные из контекста поиска, если они есть. " +
                            "Если информации в контексте нет — отвечай по своим знаниям, но явно укажи, что это не из поиска.",
                    userText + (context.length() > 0 ? "\n\n" + context : ""));

            Request request = OpenAiRequestBuilder.buildOkHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));

            long start = System.currentTimeMillis();//********
            try(Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
                long elapsed = System.currentTimeMillis() - start;//***********
                logger.info("OpenAI Гугл запрос занял {} мс", elapsed);//**********
                return extractContent(response);
            }

        } catch (IOException e) {
            logger.error("Ошибка сети при вызове OpenAI", e);
            throw new OpenAiServiceException("Проблема с сетью или OpenAI API", e);
        } catch (Exception e) {
            logger.error("Неизвестная ошибка при работе с OpenAI", e);
            throw new OpenAiServiceException("Неизвестная ошибка", e);
        }
    }

    /**
     * Генерирует прогноз погоды
     *
     * @param location       - название локации для которой нужен прогноз
     * @param rawWeatherJson - данные пришедшие из погодного API в формате JSON
     * @return - прогноз погоды
     */
    public String generateWeatherResponse(String location, String rawWeatherJson) {
        try {
            String prompt = """
                    У нас есть данные о погоде (формат JSON):
                    %s
                    
                    Игнорируй все форматы и JSON. Составь короткий дружелюбный прогноз с рекомендацией. Каждый параметр с новой строки, на русском языке в 3–4 предложения с эмодзи.
                    """.formatted(rawWeatherJson);

            ObjectNode bodyJson = OpenAiRequestBuilder.buildDefaultChatRequest(prompt);

            Request request = OpenAiRequestBuilder.buildOkHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));

            long start = System.currentTimeMillis();//********
            try(Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
                long elapsed = System.currentTimeMillis() - start;//***********

                String content = extractContent(response);

                if (content == null || content.isBlank()) {
                    return "К сожалению, не удалось сформировать прогноз для " + location;
                }
                logger.info("OpenAI погодный запрос занял {} мс", elapsed);//**********
                return content.trim();
            }

        } catch (IOException e) {
            logger.error("Ошибка сети при вызове OpenAI", e);
            throw new OpenAiServiceException("Проблема с сетью или OpenAI API", e);
        } catch (Exception e) {
            logger.error("Неизвестная ошибка при работе с OpenAI", e);
            throw new OpenAiServiceException("Неизвестная ошибка", e);
        }
    }

    /**
     * Извлекает текстовое содержимое из JSON-ответа OpenAI.
     *
     * @param response HTTP-ответ от OpenAI API
     * @return текст ответа модели (может быть пустым, если API не вернул content)
     * @throws IOException если парсинг JSON завершился ошибкой
     */
    private String extractContent(Response response) throws IOException {
        JsonNode json = objectMapper.readTree(response.body().string());
        if (json.has("error")) {
            return "OpenAI API вернул ошибку: " + json.get("error").get("message").asText();
        }
        String content = json.at("/choices/0/message/content").asText(null);
        if (content == null || content.isBlank()) {
            return "OpenAI API не вернул содержимого ответа.";
        }
        return content.trim();

    }
}
