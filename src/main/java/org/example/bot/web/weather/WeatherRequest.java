package org.example.bot.web.weather;

public record WeatherRequest(String location, WeatherPeriod period) {
}
