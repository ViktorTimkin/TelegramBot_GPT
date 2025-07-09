package org.example.bot;

import java.util.List;

/**
 * RequestClassifier - определяет по ключевым словам нужность поиска актуальной информации
 */
public class RequestClassifier {
    private static final List<String> keyWords = List.of(
            "погода", "температура", "курс", "доллар", "евро", "тенге", "лира", "рубля", "где купить",
            "новости", "события", "сегодня", "завтра", "цена", "цены", "стоимость", "дёшево", "низким ценам",
            "низкая цена", "сколько стоит", "трафик", "пробки", "дорога", "расписание", "актуальный",
            "актуальная", "дешевле", "дороже", "где заказать", "где арендовать", "2025", "Озон", "ВБ"
    );

    /**
     * Анализирует текст запроса пользователя и определяет, относится ли он к поиску актуальной информации.
     *
     * @param userText текст сообщения пользователя
     * @return true, если запрос содержит хотя бы одно ключевое слово
     */
    public static boolean isActualInfoRequest (String userText) {
        String text = userText.toLowerCase();
        return keyWords.stream().anyMatch(text::contains);
    }
}
