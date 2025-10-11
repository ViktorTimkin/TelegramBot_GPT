package org.example.bot.web.weather;

import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Request;

import java.io.IOException;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Response;
import org.example.bot.config.ApiConfig;
import org.example.bot.util.OpenAiRequestBuilder;

import static org.example.bot.util.HttpClientProvider.COMMON_HTTP_CLIENT;

/**
 * Класс используется для извлечения названия населённого пункта
 * и временного периода (сегодня, завтра, неделя) из пользовательского запроса о погоде.
 * Извлекается с помощью gpt.
 */
public class WeatherLocationExtractor {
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

            Request request = OpenAiRequestBuilder.buildOkHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));

            try(Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("Ошибка OpenAI API: " + response.code() + " - " + response.message());
                }
                String responseBody  = response.body().string();
                JsonNode jsonNode = objectMapper.readTree(responseBody );

                String content = jsonNode.at("/choices/0/message/content").asText();
                content = content
                        .replace("```json", "")
                        .replace("```", "")
                        .trim();
                JsonNode parsed = objectMapper.readTree(content);
                String location = parsed.has("location") ? parsed.get("location").asText(null) : null;
                return new WeatherRequest(location, null);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return new WeatherRequest(null, null);
        }
    }
}
