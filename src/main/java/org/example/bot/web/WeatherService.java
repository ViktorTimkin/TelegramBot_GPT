package org.example.bot.web;

import java.util.List;

public class WeatherService {
    //Основной метод который всё объединит
    public String analyzeRequestWeather(String userQuery) {

    }
    // По запросу определить долготу и широту города
    private String detectLocation(String query) {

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

    enum WeatherPeriod {
        TODAY, TOMORROW, THIS_WEEK
    }
}
