package org.example.bot.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.unfbx.chatgpt.OpenAiClient;
import org.example.bot.config.ApiConfig;
import org.example.bot.exception.OpenAiServiceException;
import org.example.bot.web.price.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.IOException;
import java.net.http.HttpClient;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
     * @param text   - текст, который нужно отправить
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

    /**
     * Отправляет текстовое сообщение пользователя напрямую в OpenAI GPT-5 и возвращает сгенерированный ответ.
     *
     * @param userText - текстовое сообщение пользователя
     * @return - сгенерированный ответ
     */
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

            // Достаём текст ответа
            JsonNode json = objectMapper.readTree(response.body());
            return json.at("/choices/0/message/content").asText();

        } catch (IOException | InterruptedException e) {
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
     * @param userText - запрос пользователя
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

            // Формируем JSON через Jackson для безопасности
            ObjectNode root = objectMapper.createObjectNode();
            root.put("model", "gpt-5");

            ArrayNode messages = objectMapper.createArrayNode();

            messages.addObject()
                    .put("role", "system")
                    .put("content", "Ты помощник. Используй данные из контекста поиска, если они есть. " +
                            "Если информации в контексте нет — отвечай по своим знаниям, но явно укажи, что это не из поиска.");

            messages.addObject()
                    .put("role", "user")
                    .put("content", userText + (context.length() > 0 ? "\n\n" + context : ""));

            root.set("messages", messages);

            String body = objectMapper.writeValueAsString(root);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().get(0))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode json = objectMapper.readTree(response.body());

            return json.at("/choices/0/message/content").asText();

        } catch (IOException | InterruptedException e) {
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
     * @param location - название локации для которой нужен прогноз
     * @param rawWeatherJson - данные пришедшие из погодного API в формате JSON
     * @return - прогноз погоды
     */
    public String generateWeatherResponse(String location, String rawWeatherJson) {
        try {
            String prompt = """
            У нас есть данные о погоде (формат JSON):
            %s

            Игнорируй все форматы и JSON. Составь короткий дружелюбный прогноз. Каждый параметр с новой строки, на русском языке в 3–4 предложения с эмодзи.
            """.formatted(rawWeatherJson);

            // Создаём JSON тела запроса безопасно через ObjectMapper
            ObjectNode root = objectMapper.createObjectNode();
            root.put("model", "gpt-5");

            ArrayNode messages = root.putArray("messages");
            ObjectNode userMessageNode = objectMapper.createObjectNode();
            userMessageNode.put("role", "user");
            userMessageNode.put("content", prompt);
            messages.add(userMessageNode);

            String body = objectMapper.writeValueAsString(root);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().get(0))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // Парсим ответ
            JsonNode jsonNode = objectMapper.readTree(response.body());
            String content = jsonNode.at("/choices/0/message/content").asText();

            if (content == null || content.isBlank()) {
                return "К сожалению, не удалось сформировать прогноз для " + location;
            }

            return content.trim();

        } catch (IOException | InterruptedException e) {
            logger.error("Ошибка сети при вызове OpenAI", e);
            throw new OpenAiServiceException("Проблема с сетью или OpenAI API", e);
        } catch (Exception e) {
            logger.error("Неизвестная ошибка при работе с OpenAI", e);
            throw new OpenAiServiceException("Неизвестная ошибка", e);
        }
    }
}
