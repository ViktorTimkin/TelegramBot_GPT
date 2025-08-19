package org.example.bot.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.unfbx.chatgpt.OpenAiClient;
import com.unfbx.chatgpt.entity.chat.*;
import org.example.bot.config.ApiConfig;
import org.example.bot.web.price.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import java.net.http.HttpClient;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;



/**
 * Главный класс телеграмм бота на основе TelegramLongPollingBot.
 * Отвечает за получение обновлений от телеги, отправку текстовых сообщений и генерацию ответов от OpenAI.
 */
public class BotGPT extends TelegramLongPollingBot {

    private final OpenAiClient openAiClient = OpenAiClient.builder()
            .apiKey(ApiConfig.getKeyOpenAi())
            .build();
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handlers handlers = new Handlers(this, executor);
    private final Logger logger = LoggerFactory.getLogger(BotGPT.class);
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getBotUsername() {
        return ApiConfig.getNameBot();
    }

    @Override
    public String getBotToken() {
        return ApiConfig.getTokenBot();
    }

    public OpenAiClient getOpenAiClient() {
        return openAiClient;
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
     * @param text - текст, который нужно отправить
     */
    public void sendTextMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        message.setParseMode("Markdown");

        try {
            execute(message);
        } catch (TelegramApiException e) {
            logger.error("Ошибка при отправке сообщения в Telegram", e);
        }
    }
    public String generateResponse(String userText) {
        try {
            // JSON тела запроса
            String body = """
                {
                  "model": "gpt-5",
                  "messages": [
                    {"role": "user", "content": "%s"}
                  ]
                }
                """.formatted(userText.replace("\"", "'"));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().get(0))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            logger.info("Ответ от OpenAI: {}", response.body());

            // Достаём текст ответа
            JsonNode json = objectMapper.readTree(response.body());
            return json.at("/choices/0/message/content").asText();

        } catch (Exception e) {
            logger.error("Ошибка при прямом вызове OpenAI API", e);
            return "Произошла ошибка при взаимодействии с OpenAI.";
        }
    }

    public String generateResponseWithSearch(String userText, List<SearchResult> searchResults) {
        try {
            // Формируем контекст с результатами поиска
            StringBuilder context = new StringBuilder("Найдено в интернете по запросу:\n\n");
            for (SearchResult r : searchResults) {
                context.append("🔹 ").append(r.title()).append("\n")
                        .append(r.snippet()).append("\n")
                        .append(r.link()).append("\n\n");
            }
            context.append("Сформируй ответ, используя эти данные.");

            // JSON-запрос для GPT-5
            String body = """
        {
          "model": "gpt-5",
          "messages": [
            {"role": "system", "content": "Ты помощник, использующий факты из контекста."},
            {"role": "user", "content": "%s"}
          ]
        }
        """.formatted((userText + "\n\n" + context).replace("\"", "'"));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().get(0))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode json = objectMapper.readTree(response.body());
            return json.at("/choices/0/message/content").asText();

        } catch (Exception e) {
            logger.error("Ошибка при вызове GPT-5 с Web Search", e);
            return "Произошла ошибка при поиске информации.";
        }
    }

/*    public String generateResponseWithSearch(String userText) {
        try {
            // Собираем JSON-запрос вручную
            String body = """
        {
          "model": "gpt-5",
          "messages": [
            {"role": "user", "content": "%s"}
          ],
          "tools": [
            {"type": "function"}
          ]
        }
        """.formatted(userText.replace("\"", "'"));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + "***REMOVED***")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            logger.info("Ответ от OpenAI: {}", response.body());

            // Достаём контент из JSON
            JsonNode json = objectMapper.readTree(response.body());
            String text = json.at("/choices/0/message/content").asText();

            // Проверяем, есть ли tool_calls → тогда добавляем ссылки
            JsonNode toolCalls = json.at("/choices/0/message/tool_calls");
            if (!toolCalls.isMissingNode()) {
                StringBuilder links = new StringBuilder("\n\n🔗 Источники:\n");
                for (JsonNode tool : toolCalls) {
                    JsonNode results = tool.get("search_results");
                    if (results != null && results.isArray()) {
                        for (JsonNode r : results) {
                            links.append("• ")
                                    .append(r.get("title").asText())
                                    .append(" — ")
                                    .append(r.get("url").asText())
                                    .append("\n");
                        }
                    }
                }
                text += links.toString();
            }

            return text;

        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API с Web Search", e);
            return "Произошла ошибка при поиске информации.";
        }
    }*/


    /**
     * Отправляет запрос к OpenAI на генерацию текста и возвращает ответ.
     *
     * @param userText - текст пользователя
     * @return ответ сгенерированный OpenAI;
     */
/*    public String generateResponse(String userText) {
        try {
            Message userMessage = Message.builder()
                    .role(BaseMessage.Role.USER)
                    .content(userText)
                    .build();

            ChatCompletion request = ChatCompletion.builder()
                    .model("gpt-5")
                    .messages(Collections.singletonList(userMessage))
                    .build();

            logger.info("Запрос к OpenAI: {}", request);

            ChatCompletionResponse response = openAiClient.chatCompletion(request);
            return response.getChoices().getFirst().getMessage().getContent();
        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API", e);
            return "Произошла ошибка при взаимодействии с OpenAI либо бот отключен.";
        }
    }*/

    /**
     * Получает информацию 3-4 сайтов и вместе с запросом отправляет в OpenAI и возвращает ответ
     * @param userText - текст пользователя
     * @param searchResults - содержит информацию первых 3-4 сайтов
     * @return ответ сгенерированный OpenAI;
     */
/*    public String generateResponseWithSearch(String userText, List<SearchResult> searchResults) {
        StringBuilder context = new StringBuilder(
                "Найдено в интернете по запросу:\n\n"
        );
        for (SearchResult r : searchResults) {
            context.append("🔹 ").append(r.title()).append("\n")
                    .append(r.snippet()).append("\n")
                    .append(r.content()).append("\n")
                    .append(r.link()).append("\n\n");
        }
        context.append("По этим данным сформируй чёткий ответ.");

        Message user  = Message.builder()
                .role(BaseMessage.Role.USER)
                .content(userText + "\n\n" + context)
                .build();

        ChatCompletion request = ChatCompletion.builder()
                .model("gpt-5")
                .messages(List.of(
                        Message.builder()
                                .role(BaseMessage.Role.SYSTEM)
                                .content("Ты помощник, используешь факты из контекста выше.")
                                .build(),
                        user
                ))
                .maxTokens(800)
                .build();
        logger.info("Запрос: {}", request);
        ChatCompletionResponse response = openAiClient.chatCompletion(request);
        return response.getChoices().getFirst().getMessage().getContent();
    }*/
}
