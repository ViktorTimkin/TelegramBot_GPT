package org.example.bot.web.weather;

import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static org.example.bot.util.HttpClientProvider.COMMON_HTTP_CLIENT;

/**
 * Класс получает прогноз погоды по геолокации
 * с использованием OpenStreetMap (Nominatim) и Open-Meteo API.
 * Получает сырой JSON с данными для отправки в OpenAI.
 */
public class WeatherService {
    private static final Logger logger = LoggerFactory.getLogger(WeatherService.class);
    private static final String USER_AGENT = "Java WeatherBot";

    /**
     * Основной метод, получает прогноз погоды по заданному населенному пункту и временному периоду.
     *
     * @param location - название населенного пункта
     * @param period   - временной период (сегодня, завтра, неделя)
     * @return прогноз погоды или сообщение об ошибке
     */
    public String getWeatherForecast(String location, WeatherPeriod period) {
        try {
            Coordinates coordinates = geocodeLocation(location);
            if (coordinates == null) {
                return "Не удалось определить координаты для местности: " + location;
            }
            return fetchForecast(coordinates, location, period);
        } catch (Exception e) {
            logger.error("Ошибка при получении прогноза", e);
            return "Не удалось получить прогноз погоды для " + location;
        }
    }

    /**
     * Определяет координаты (широту и долготу) по названию населенного пункта
     * с использованием OpenStreetMap (Nominatim).
     *
     * @param locationName - название населённого пункта
     * @return координаты или null, если местоположение не найдено
     */
    private Coordinates geocodeLocation(String locationName) throws IOException {
        String encoded = URLEncoder.encode(locationName, StandardCharsets.UTF_8);
        String url = "https://nominatim.openstreetmap.org/search?format=json&q=" + encoded;

        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build();

        try (Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return null;
            }

            JSONArray array = new JSONArray(response.body().string());
            if (array.isEmpty()) {
                return null;
            }

            JSONObject object = array.getJSONObject(0);
            double lat = Double.parseDouble(object.getString("lat"));
            double lon = Double.parseDouble(object.getString("lon"));

            return new Coordinates(lat, lon);
        }
    }

    /**
     * Делает запрос к Open-Meteo API и возвращает отформатированный прогноз погоды.
     *
     * @param coords   - координаты местности
     * @param location - имя населённого пункта
     * @param period   - период прогноза
     * @return строка с прогнозом
     */
    private String fetchForecast(Coordinates coords, String location, WeatherPeriod period) throws IOException {
        String url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&daily=weathercode,temperature_2m_max,temperature_2m_min,precipitation_sum,windspeed_10m_max&timezone=auto",
                coords.lat, coords.lon
        );

        Request request = new Request.Builder().url(url).build();

        try (Response response = COMMON_HTTP_CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return "Не удалось получить прогноз погоды";
            }

            JSONObject json = new JSONObject(response.body().string());
            JSONObject daily = json.getJSONObject("daily");
            JSONArray dates = daily.getJSONArray("time");
            JSONArray codes = daily.getJSONArray("weathercode");
            JSONArray tMin = daily.getJSONArray("temperature_2m_min");
            JSONArray tMax = daily.getJSONArray("temperature_2m_max");
            JSONArray precip = daily.getJSONArray("precipitation_sum");
            JSONArray wind = daily.getJSONArray("windspeed_10m_max");

            int startIndex = switch (period) {
                case TODAY -> 0;
                case TOMORROW -> 1;
                case THIS_WEEK -> 0; // прогноз сегодня и далее ->
            };
            int endIndex = switch (period) {
                case TODAY, TOMORROW -> startIndex + 1;
                case THIS_WEEK -> Math.min(dates.length(), 5); // на 5 дней
            };

            JSONArray result = new JSONArray();
            for (int i = startIndex; i < endIndex; i++) {
                JSONObject day = new JSONObject();
                day.put("date", dates.getString(i));
                day.put("weather_code", codes.getInt(i));
                day.put("temp_min", tMin.getDouble(i));
                day.put("temp_max", tMax.getDouble(i));
                day.put("precipitation", precip.getDouble(i));
                day.put("wind_speed", wind.getDouble(i));
                result.put(day);
            }

            // возвращаем JSON строку
            JSONObject output = new JSONObject();
            output.put("location", location);
            output.put("forecast", result);

            return output.toString();
        }
    }

    public record Coordinates(double lat, double lon) {
    }
}
