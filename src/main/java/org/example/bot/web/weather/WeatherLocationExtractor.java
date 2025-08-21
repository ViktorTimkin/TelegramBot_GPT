package org.example.bot.web.weather;

import com.unfbx.chatgpt.entity.chat.*;
import com.unfbx.chatgpt.OpenAiClient;
import org.json.JSONObject;

import java.util.Collections;

/**
 * Класс используется для извлечения названия населённого пункта
 * и временного периода (сегодня, завтра, неделя) из пользовательского запроса о погоде.
 * Извлекается с помощью OpenAI (GPT).
 */
public class WeatherLocationExtractor {

    private final OpenAiClient openAiClient;

    public WeatherLocationExtractor(OpenAiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    /**
     * Анализирует и извлекает название населённого пункта.
     *
     * @param userMessage текст сообщения пользователя
     * @return {@link WeatherRequest}, содержащий название населённого пункта и период,
     * либо null, если определить не удалось
     */
    public WeatherRequest extractLocation(String userMessage) {
        String prompt = """
                Пользователь спрашивает о погоде. Извлеки из текста название населённого пункта в именительном падеже,
                и верни в JSON формате. Без пояснений.
                
                Формат:
                { "location": "название" }
                
                Если нельзя определить населённый пункт, верни:
                { "location": null }
                
                Сообщение:
                %s
                """.formatted(userMessage);

        Message message = Message.builder()
                .role(BaseMessage.Role.USER)
                .content(prompt)
                .build();

        ChatCompletion request = ChatCompletion.builder()
                .model("gpt-3.5-turbo")
                .messages(Collections.singletonList(message))
                .temperature(0.2)
                .build();

        ChatCompletionResponse response = openAiClient.chatCompletion(request);
        String result = response.getChoices().getFirst().getMessage().getContent();

        // Преобразуем результат в JSON и извлекаем данные
        JSONObject json = new JSONObject(result);
        String location = json.optString("location", null);
        String periodStr = json.optString("period", null);

        WeatherPeriod period = null;
        if (periodStr != null) {
            try {
                period = WeatherPeriod.valueOf(periodStr);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return new WeatherRequest(location, period);
    }
}
