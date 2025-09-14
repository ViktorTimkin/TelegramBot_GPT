package org.example.bot.web;

import java.util.List;


/**
 * RequestClassifier - определяет по ключевым словам нужность поиска актуальной информации
 */
public class RequestClassifier {
    private static final List<String> ACTUAL_SEARCH = List.of(
            // Цены и покупки
            "цена", "цены", "цене", "цену", "сколько стоит", "сейчас стоит",
            "стоимость", "стоймость", "купить", "продажа", "аренда", "где купить", "ссылка", "ссылку",

            // Маршруты и билеты
            "маршрут", "дорога", "как доехать", "расстояние", "билеты",

            // Новости и события
            "новости", "события", "последние", "свежие", "актуальная", "актуальный", "актуальную"
    );


    private static final List<String> WEATHER_KEYWORDS = List.of(
            "погода", "погоду", "будет дождь", "будет снег", "температура", "будет ветер", "жарко", "холодно",
            "дождливо"
    );
    private static final List<String> CURRENCY_KEYWORDS = List.of(
            "курс", "доллар", "доллара", "рубля", "рублей"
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
        if (ACTUAL_SEARCH.stream().anyMatch(text::contains)) return Category.ACTUAL_SEARCH;
        if (CURRENCY_KEYWORDS.stream().anyMatch(text::contains)) return Category.CURRENCY;
        return Category.OTHER;
    }
}
