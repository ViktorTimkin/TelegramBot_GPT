package org.example.bot.web.weather;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.example.bot.config.ApiConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.bot.util.OpenAiRequestBuilder;

/**
 * Класс используется для извлечения названия населённого пункта
 * и временного периода (сегодня, завтра, неделя) из пользовательского запроса о погоде.
 * Извлекается с помощью gpt.
 */
public class WeatherLocationExtractor {
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Анализирует и извлекает название населённого пункта.
     *
     * @param userText текст сообщения пользователя
     * @return {@link WeatherRequest}, содержащий название населённого пункта и период,
     * либо null, если определить не удалось
     */
    public WeatherRequest extractLocation(String userText) {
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
                    """.formatted(userText);

            ObjectNode userMessage = OpenAiRequestBuilder.buildUserMessage(prompt);
            ObjectNode bodyJson = OpenAiRequestBuilder.buildChatRequest("gpt-5-mini", List.of(userMessage));

            HttpRequest request = OpenAiRequestBuilder.buildHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            JsonNode jsonNode = objectMapper.readTree(response.body());
            String content = jsonNode.at("/choices/0/message/content").asText();
            content = content
                    .replace("```json", "")
                    .replace("```", "")
                    .trim();
            JsonNode parsed = objectMapper.readTree(content);
            String location = parsed.has("location") ? parsed.get("location").asText(null) : null;
            return new WeatherRequest(location, null);
        } catch (Exception e) {
            e.printStackTrace();
            return new WeatherRequest(null, null);
        }
    }
}
