package org.example.bot.web.weather;

import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Request;

import java.io.IOException;
import java.util.Set;
import java.util.Map;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Response;
import org.example.bot.config.ApiConfig;
import org.example.bot.util.OpenAiRequestBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.example.bot.util.HttpClientProvider.COMMON_HTTP_CLIENT;

/**
 * Класс используется для извлечения названия населённого пункта
 * и временного периода (сегодня, завтра, неделя) из пользовательского запроса о погоде.
 * Извлекается с помощью gpt.
 */
public class WeatherLocationExtractor {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final Logger logger = LoggerFactory.getLogger(WeatherLocationExtractor.class);
    private static final Map<String, Set<String>> LOCATION_DICTIONARY = Map.of(
            "Москва", Set.of("москва", "москве", "москву", "москвой", "о москве", "в москве", "из москвы"),
            "Санкт-Петербург", Set.of("петербург", "санкт-петербург", "в петербурге", "из петербурга"),
            "Самара", Set.of("самара", "самаре", "самару", "из самары", "в самаре"),
            "Октябрьский", Set.of("октябрьский", "в октябрьском", "из октябрьского", "для октябрьского",
                    "октябрьского", "октябрьскому", "октябрьском", "октябрьским"),
            "Уфа", Set.of("уфа", "уфе", "в уфе", "из уфы", "для уфы", "уфу", "уфой"),
            "Нижнее Аврюзово", Set.of("нижнее аврюзово", "в нижнем аврюзове", "в нижнем аврюзова", "из нижнего аврюзова",
                    "для нижнего аврюзова", "нижнего аврюзова", "нижнему аврюзову",
                    "нижним аврюзовом", "в нижнее аврюзово", "нижнем аврюзово"),
            "Верхнее Аврюзово", Set.of("верхнее аврюзово", "в верхнем аврюзове", "из верхнего аврюзова",
                    "для верхнего аврюзова", "верхнего аврюзова", "верхнему аврюзову",
                    "верхним аврюзовом", "в верхнее аврюзово"),
            "Сайраново", Set.of("сайраново", "в сайраново", "из сайраново", "для сайраново",
                    "сайранова", "сайранову", "сайрановом", "сайрановым"),
            "Кандры", Set.of("кандры", "в кандрах", "из кандр", "для кандр",
                    "кандрах", "кандрам", "кандрами"),
            "Казань", Set.of("казань", "в казани", "из казани", "для казани", "казани", "казанью")
    );

    /**
     * Анализирует и извлекает название населённого пункта.
     *
     * @param userText текст сообщения пользователя
     * @return {@link WeatherRequest}, содержащий название населённого пункта и период,
     * либо null, если определить не удалось
     */
    public WeatherRequest extractLocation(String userText) {
        String city = findCity(userText);
        if (city != null) {
            return new WeatherRequest(city, null);
        }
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
            ObjectNode bodyJson = OpenAiRequestBuilder.buildChatRequest("gpt-5.2-nano", List.of(userMessage));

            Request request = OpenAiRequestBuilder.buildOkHttpRequest(bodyJson, ApiConfig.getKeyOpenAi().get(0));

            try (Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("Ошибка OpenAI API: " + response.code() + " - " + response.message());
                }
                String responseBody = response.body().string();
                JsonNode jsonNode = objectMapper.readTree(responseBody);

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
            logger.error("Ошибка при определении местоположения", e);
            return new WeatherRequest(null, null);
        }
    }

    /**
     * Пытается найти город из словаря в тексте пользователя
     */
    private String findCity(String userText) {
        String userTextLower = userText.toLowerCase();
        for (var entry : LOCATION_DICTIONARY.entrySet()) {
            for (String form : entry.getValue()) {
                if (userTextLower.contains(form)) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }
}
