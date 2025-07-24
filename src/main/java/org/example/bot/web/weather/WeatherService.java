package org.example.bot.web.weather;

import okhttp3.OkHttpClient;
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

public class WeatherService {
    private static final OkHttpClient client = new OkHttpClient();
    private static final Logger logger = LoggerFactory.getLogger(WeatherService.class);

    public String getWeatherForecast(String location, WeatherPeriod period) {
        try {
            logger.info("Пытаемся определить координаты для: {}", location);
            Coordinates coordinates = geocodeLocation(location);
            if (coordinates == null) {
                return "Не удалось определить координаты для местности: " + location;
            }

            logger.info("Получены координаты: lat={}, lon={}", coordinates.lat, coordinates.lon);
            return fetchForecast(coordinates, location, period);
        } catch (Exception e) {
            logger.error("Ошибка при получении прогноза", e);
            return "Не удалось получить прогноз погоды для " + location;
        }
    }

    private Coordinates geocodeLocation(String locationName) throws IOException {
        String encoded = URLEncoder.encode(locationName, StandardCharsets.UTF_8);
        String url = "https://nominatim.openstreetmap.org/search?format=json&q=" + encoded;

        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", "Java WeatherBot")
                .build();

        try(Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()){
                return null;
            }
            JSONArray array = new JSONArray(response.body().string());
            if (array.isEmpty()) {
                return null;
            }
            JSONObject object = array.getJSONObject(0);
            double lat = object.getDouble("lat");
            double lon = object.getDouble("lon");
            logger.info("Пытаемся определить координаты для: {}", locationName);

            return new Coordinates(lat, lon);
        }
    }

    private String fetchForecast(Coordinates coords, String location, WeatherPeriod period) throws IOException {
        String url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,windspeed_10m_max&timezone=auto",
                coords.lat, coords.lon
        );

        logger.info("Формируется запрос к Open-Meteo: {}", url);

        Request request = new Request.Builder().url(url).build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Open-Meteo ответил с кодом: {}", response.code());
                logger.error("Тело ответа: {}", response.body().string());
                return "Не удалось получить прогноз погоды";
            }

            JSONObject json = new JSONObject(response.body().string());
            JSONObject daily = json.getJSONObject("daily");
            JSONArray dates = daily.getJSONArray("time");
            JSONArray tMax = daily.getJSONArray("temperature_2m_max");
            JSONArray tMin = daily.getJSONArray("temperature_2m_min");
            JSONArray precip = daily.getJSONArray("precipitation_sum");
            JSONArray wind = daily.getJSONArray("windspeed_10m_max");

            StringBuilder sb = new StringBuilder("Прогноз погоды для " + location + ":\n\n");

            int startIndex = switch (period) {
                case TODAY -> 0;
                case TOMORROW -> 1;
                case THIS_WEEK -> 0;
            };
            int endIndex = switch (period) {
                case TODAY, TOMORROW -> startIndex + 1;
                case THIS_WEEK -> Math.min(dates.length(), 5); // например, 5 дней
            };

            for (int i = startIndex; i < endIndex; i++) {
                sb.append(String.format("📅 %s:\n", dates.getString(i)));
                sb.append(String.format("🌡️ %.1f°C / %.1f°C\n", tMin.getDouble(i), tMax.getDouble(i)));
                sb.append(String.format("💧 Осадки: %.1f мм\n", precip.getDouble(i)));
                sb.append(String.format("🌬️ Ветер: %.1f м/с\n\n", wind.getDouble(i)));
            }

            return sb.toString().trim();
        }

    }

    public record Coordinates(double lat, double lon) {
    }
}
