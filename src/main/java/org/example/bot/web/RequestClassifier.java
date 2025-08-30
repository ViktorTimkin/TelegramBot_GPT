package org.example.bot.web;

import java.util.List;


/**
 * RequestClassifier - определяет по ключевым словам нужность поиска актуальной информации
 */
public class RequestClassifier {
    private static final List<String> PRICE_KEYWORDS = List.of(
            "цена", "цены", "цене", "цену", "сколько стоит", "купить", "продажа", "от", "до", "сейчас стоит",
            "актуальная", "актуальный", "актуальную", "где купить", "стоймость", "ссылка", "ссылку"
    );
    private static final List<String> REAL_ESTATE_KEYWORDS = List.of(
            "аренда"
    );
    private static final List<String> ROUTE_KEYWORDS = List.of(
            "маршрут", "дорога", "как доехать", "расстояние", "сколько км", "билеты"
    );
    private static final List<String> NEWS_KEYWORDS = List.of(
            "новости", "что случилось", "события", "пресс", "обзор"
    );
    private static final List<String> WEATHER_KEYWORDS = List.of(
            "погода", "погоду", "будет дождь", "будет снег", "температура", "будет ветер", "жарко", "холодно",
            "дождливо"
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
    public static Category classify(String userText) {
        String text = userText.toLowerCase();
        if (WEATHER_KEYWORDS.stream().anyMatch(text::contains)) return Category.WEATHER;
        if (PRICE_KEYWORDS.stream().anyMatch(text::contains)) return Category.PRICE;

        if (ROUTE_KEYWORDS.stream().anyMatch(text::contains)) return Category.ROUTE;
        if (NEWS_KEYWORDS.stream().anyMatch(text::contains)) return Category.NEWS;

        if (CURRENCY_KEYWORDS.stream().anyMatch(text::contains)) return Category.CURRENCY;
        if (REAL_ESTATE_KEYWORDS.stream().anyMatch(text::contains)) return Category.REAL_ESTATE;
        return Category.OTHER;
    }
}
