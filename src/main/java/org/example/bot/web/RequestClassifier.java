package org.example.bot.web;

import java.util.List;


/**
 * RequestClassifier - определяет по ключевым словам нужность поиска актуальной информации
 */
public class RequestClassifier {
    private static final List<String> PRICE_KEYWORDS = List.of(
            "цена", "сколько стоит", "купить", "продажа", "от", "до"
    );
    private static final List<String> ROUTE_KEYWORDS = List.of(
            "маршрут", "дорога", "как доехать", "расстояние", "сколько км"
    );
    private static final List<String> NEWS_KEYWORDS = List.of(
            "новости", "что случилось", "события", "пресс", "обзор"
    );
    private static final List<String> WEATHER_KEYWORDS = List.of(
            "погода", "погоду"
    );
    private static final List<String> CURRENCY_KEYWORDS = List.of(
            "курс", "валюта", "доллар", "доллара", "рубля", "рублей"
    );

    /**
     * Анализирует текст запроса пользователя и определяет, относится ли он к поиску актуальной информации.
     *
     * @param userText текст сообщения пользователя
     * @return true, если запрос содержит хотя бы одно ключевое слово
     */
    public static Category classify (String userText) {
        String text = userText.toLowerCase();
        if (PRICE_KEYWORDS.stream().anyMatch(text::contains)) return Category.PRICE;
        if (ROUTE_KEYWORDS.stream().anyMatch(text::contains)) return Category.ROUTE;
        if (NEWS_KEYWORDS.stream().anyMatch(text::contains)) return Category.NEWS;
        if (WEATHER_KEYWORDS.stream().anyMatch(text::contains)) return Category.WEATHER;
        if (CURRENCY_KEYWORDS.stream().anyMatch(text::contains)) return Category.CURRENCY;
        return Category.OTHER;
    }
}
