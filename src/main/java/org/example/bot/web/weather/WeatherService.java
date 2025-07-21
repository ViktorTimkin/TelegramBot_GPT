package org.example.bot.web.weather;

import java.util.List;

public class WeatherService  {
    //Основной метод который всё объединит
    public String analyzeRequestWeather(String userQuery) {
        String cityName = extractCityName(userQuery);
        Coordinates coordinates = detectLocation(,cityName);
        WeatherForecast weatherForecast = getWeatherForecast(coordinates);
        return formatWeatherReport(cityName, weatherForecast);
    }
    // метод который по ключевым словам будет извлекать название города
    private String extractCityName(String text){

    }
    // По запросу определить долготу и широту города
    private String detectLocation(Coordinates coordinates, String cityName) {

    }
    // Получить прогноз по названию города
    private WeatherForecast getWeatherForecast(Coordinates coords) {

    }
    //сформировать текст ответа для пользователя или отправить данные ИИ для формирования ответа
    private String formatWeatherReport(String cityName, WeatherForecast forecast) {

    }

    public static class WeatherForecast {
        public List<DayForecast> daily;

        public static class DayForecast {
            public String date;
            public double temperatureMax;
            public double temperatureMin;
            public double precipitation; // мм
            public double windSpeed;     // м/с
        }
    }

    public record Coordinates(double lat, double lon) {}

}
