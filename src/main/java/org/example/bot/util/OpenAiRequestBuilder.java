package org.example.bot.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * Вспомогательный класс искореняющий дубликаты
 */
public class OpenAiRequestBuilder {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Создаёт JSON объект сообщения от пользователя.
     */
    public static ObjectNode buildUserMessage(String content) {
        ObjectNode msg = objectMapper.createObjectNode();
        msg.put("role", "user");
        msg.put("content", content);
        return msg;
    }

    /**
     * Создаёт JSON объект системного сообщения.
     */
    public static ObjectNode buildSystemMessage(String content) {
        ObjectNode msg = objectMapper.createObjectNode();
        msg.put("role", "system");
        msg.put("content", content);
        return msg;
    }

    /**
     * Создаёт тело запроса к OpenAI API.
     *
     * @param model    название модели
     * @param messages список сообщений (user/system/assistant)
     */
    public static ObjectNode buildChatRequest(String model, List<ObjectNode> messages) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", model);

        ArrayNode arrayNode = objectMapper.createArrayNode();
        messages.forEach(arrayNode::add);
        root.set("messages", arrayNode);

        return root;
    }

    /**
     * Превращает JSON-объект запроса в строку.
     */
    public static String buildRequestBody(ObjectNode bodyJson) throws JsonProcessingException {
        return objectMapper.writeValueAsString(bodyJson);
    }

    /**
     * готовый {@link HttpRequest} для OpenAI API.
     * @param bodyJson JSON-объект запроса
     * @param apiKey   ключ OpenAI
     * @return объект {@link HttpRequest}
     * @throws JsonProcessingException если сериализация JSON завершилась ошибкой
     */
    public static HttpRequest buildHttpRequest(ObjectNode bodyJson, String apiKey) throws JsonProcessingException {
        String body = objectMapper.writeValueAsString(bodyJson);
        return HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /**
     *
     * готовый {@link Request} для OpenAI API.
     * @param bodyJson JSON-объект запроса
     * @param apiKey   ключ OpenAI
     * @return объект {@link Request}
     * @throws JsonProcessingException если сериализация JSON завершилась ошибкой
     */
    public static Request buildOkHttpRequest(ObjectNode bodyJson, String apiKey) throws JsonProcessingException {
        String body = buildRequestBody(bodyJson);
        MediaType mediaType = MediaType.parse("application/json");
        RequestBody requestBody = RequestBody.create(mediaType, body);

        return new Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .post(requestBody)
                .build();
    }

    /**
     * Формирует JSON-запрос для модели на основе переданных пользовательских сообщений.
     *
     * @param contents массив строк, каждая из которых будет добавлена как отдельное сообщение пользователя
     * @return ObjectNode, представляющий JSON-запрос для Chat API с моделью по умолчанию
     */

    public static ObjectNode buildDefaultChatRequest(String... contents) {
        List<ObjectNode> messages = new ArrayList<>();
        for (String content : contents) {
            messages.add(buildUserMessage(content));
        }
        return buildChatRequest("gpt-5", messages);
    }

    /**
     * Формирует JSON-запрос для модели, включающий системное сообщение и сообщение пользователя.
     *
     * @param systemMessage текст системного сообщения, который задает контекст для модели
     * @param userMessage   текст сообщения пользователя
     * @return ObjectNode, представляющий JSON-запрос для Chat API с моделью по умолчанию
     */

    public static ObjectNode buildDefaultChatRequestWithSystem(String systemMessage, String userMessage) {
        List<ObjectNode> messages = new ArrayList<>();
        messages.add(buildSystemMessage(systemMessage));
        messages.add(buildUserMessage(userMessage));
        return buildChatRequest("gpt-5", messages);
    }

}
