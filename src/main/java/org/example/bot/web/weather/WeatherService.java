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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Класс получает прогноз погоды по геолокации
 * с использованием OpenStreetMap (Nominatim) и Open-Meteo API.
 * Формирует текст пользователю с рекомендациями.
 */
public class WeatherService {
    private static final OkHttpClient client = new OkHttpClient();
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

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return null;
            }

            JSONArray array = new JSONArray(response.body().string());
            if (array.isEmpty()) {
                return null;
            }

            JSONObject object = array.getJSONObject(0);
            double lat = object.getDouble("lat");
            double lon = object.getDouble("lon");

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

        try (Response response = client.newCall(request).execute()) {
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

            StringBuilder sb = new StringBuilder("📍 Прогноз погоды, *" + location + "*:\n\n");

            int startIndex = switch (period) {
                case TODAY -> 0;
                case TOMORROW -> 1;
                case THIS_WEEK -> 0; // прогноз сегодня и далее ->
            };
            int endIndex = switch (period) {
                case TODAY, TOMORROW -> startIndex + 1;
                case THIS_WEEK -> Math.min(dates.length(), 5); // на 5 дней
            };

            for (int i = startIndex; i < endIndex; i++) {
                String date = formatDate(dates.getString(i));
                String icon = getWeatherIcon(codes.getInt(i));
                double min = tMin.getDouble(i);
                double max = tMax.getDouble(i);
                double rain = precip.getDouble(i);
                double windSpeed = wind.getDouble(i);
                String windEmoji = getWindEmoji(windSpeed);

                sb.append(String.format("📅 *%s*\n", date));
                sb.append(String.format("%s\n", icon));
                sb.append(String.format("🌡️ %.1f°C / %.1f°C\n", min, max));
                sb.append(String.format("💧 Осадки: %.1f мм\n", rain));
                sb.append(String.format("🌬️ Ветер: %.1f м/с %s\n\n", windSpeed, windEmoji));
                sb.append(generateAdvice(max, rain, windSpeed)).append("\n\n");
            }
            return sb.toString().trim();
        }
    }

    /**
     * Форматирует дату в формат ДД.ММ.ГГГГ.
     */
    private String formatDate(String dateStr) {
        LocalDate date = LocalDate.parse(dateStr);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("ru"));
        return date.format(formatter);
    }

    /**
     * Возвращает эмодзи по погодному коду Open-Meteo.
     */
    private String getWeatherIcon(int code) {
        return switch (code) {
            case 0 -> "☀️ Ясно";
            case 1 -> "🌤️ В основном ясно";
            case 2 -> "⛅ Частично облачно";
            case 3 -> "☁️ Пасмурно";
            case 45, 48 -> "🌫️ Туман";
            case 51, 53, 55, 56, 57 -> "🌦️ Моросящий дождь";
            case 61, 63, 65, 66, 67 -> "🌧️ Дождь";
            case 71, 73, 75, 77 -> "❄️ Снег";
            case 80, 81, 82 -> "🌧️ Ливень";
            case 95, 96, 99 -> "⛈️ Гроза";
            default -> "🌈 Неизвестно";
        };
    }

    /**
     * Возвращает эмодзи в зависимости от силы ветра.
     */
    private String getWindEmoji(double speed) {
        if (speed < 5) return "🍃";
        if (speed < 10) return "🌬️";
        if (speed < 20) return "💨";
        return "🌪️";
    }

    /**
     * Формирует советы для пользователя на основе температуры, осадков и ветра.
     */
    private String generateAdvice(double maxTemp, double rain, double wind) {
        StringBuilder advice = new StringBuilder("📌 *Рекомендации:*\n");

        // температура
        if (maxTemp >= 30) advice.append("🥵 Очень жарко — избегайте солнца и пейте воду.\n");
        else if (maxTemp >= 26) advice.append("🌞 Жарко — лёгкая одежда и вода не помешают.\n");
        else if (maxTemp >= 18) advice.append("🌤️ Тепло — комфортная температура.\n");
        else if (maxTemp >= 12) advice.append("🍂 Прохладно — лучше надеть кофту или куртку.\n");
        else advice.append("🧥 Холодно — оденьтесь теплее.\n");

        // осадки
        if (rain > 10) advice.append("🌧️ Сильный дождь — зонт и непромокаемая обувь обязательны. Есть надувная лодка? Берите!\n");
        else if (rain > 2) advice.append("☔ Возможен дождь — возьмите зонт на всякий случай.\n");
        else if (rain > 0) advice.append("🌦️ Лёгкий дождик — по ситуации.\n");

        // ветер
        if (wind >= 15) advice.append("🌬️ Сильный ветер — будьте осторожны на улице.\n");
        else if (wind >= 8) advice.append("🍃 Ветрено — не забудьте куртку с капюшоном.\n");

        return advice.toString();
    }

    public record Coordinates(double lat, double lon) {
    }
}
