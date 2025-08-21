package org.example.bot.web.weather;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.example.bot.config.ApiConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Класс используется для извлечения названия населённого пункта
 * и временного периода (сегодня, завтра, неделя) из пользовательского запроса о погоде.
 * Извлекается с помощью OpenAI (GPT).
 */
public class WeatherLocationExtractor {
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Анализирует и извлекает название населённого пункта.
     *
     * @param userMessage текст сообщения пользователя
     * @return {@link WeatherRequest}, содержащий название населённого пункта и период,
     * либо null, если определить не удалось
     */
    public WeatherRequest extractLocation(String userMessage) {
        try {
            String prompt = """
                    Ты — извлекатель населённых пунктов.
                    Пользователь спрашивает о погоде.
                    Извлеки название населённого пункта в ИМЕНИТЕЛЬНОМ падеже.
                    Верни ЧИСТЫЙ JSON без пояснений, без обёрток Markdown.
                    
                    Формат:
                    { "location": "название" }
                    
                    Если нельзя определить населённый пункт, верни:
                    { "location": null }
                    
                    Сообщение:
                    %s
                    """.formatted(userMessage);

// Формируем JSON корректно
            ObjectNode root = objectMapper.createObjectNode();
            root.put("model", "gpt-5-mini");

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
            JsonNode jsonNode = objectMapper.readTree(response.body());
            String content = jsonNode.at("/choices/0/message/content").asText();
            content = content
                    .replace("```json", "")
                    .replace("```", "")
                    .trim();
            JsonNode parsed = objectMapper.readTree(content);
            System.out.println("DEBUG full response = " + response.body());
            String location = parsed.has("location") ? parsed.get("location").asText(null) : null;
            return new WeatherRequest(location, null);
        } catch (Exception e) {
            e.printStackTrace();
            return new WeatherRequest(null, null);
        }
    }
}
