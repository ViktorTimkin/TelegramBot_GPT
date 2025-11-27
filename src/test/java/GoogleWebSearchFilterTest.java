import okhttp3.OkHttpClient;
import org.example.bot.web.search.GoogleWebSearch;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GoogleWebSearchFilterTest {

    private GoogleWebSearch search() {
        return new GoogleWebSearch("fakeKey", "fakeCx");
    }
    /// Общий метод который проверит релевантность каждого пункта
    private boolean invokeIsRelevant(GoogleWebSearch s, String q, String t, String sn, String l) {
        try {
            var method = GoogleWebSearch.class.getDeclaredMethod(
                    "isRelevant", String.class, String.class, String.class, String.class);
            method.setAccessible(true);
            return (boolean) method.invoke(s, q, t, sn, l);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    @Test
    @DisplayName("Положительный тест релевантности в титуле")
    void relevantTitleTest_True() throws NoSuchMethodException {
        assertTrue(invokeIsRelevant(search(),
                "Симптомы диабета",
                "Первые симптомы диабета",
                "",
                ""
                ));
    }
    @Test
    @DisplayName("Отрицательный тест релевантности в титуле")
    void relevantTitleTest_False() throws NoSuchMethodException {
        assertFalse(invokeIsRelevant(search(),
                "Симптомы диабета",
                "Как приготовить блины",
                "",
                ""
        ));
    }

    @Test
    @DisplayName("Отрицательный тест релевантности сниппетов")
    void relevantSnippetTest_False() throws NoSuchMethodException {
        assertFalse(invokeIsRelevant(
                search(),
                "цена 4060 Ti",
                "Обзор процессоров",
                "Ryzen 7 7000",
                ""
        ));
    }
    @Test
    @DisplayName("Положительный тест релевантности url")
    void relevantUrlTest_True() throws NoSuchMethodException {
        assertTrue(invokeIsRelevant(
                search(),
                "обзор honda civic",
                "",
                "",
                "http://cars.com/honda_civic"
        ));
    }
    @Test
    @DisplayName("Отрицательный тест на релевантность url")
    void relevantUrlTest_False() throws NoSuchMethodException {
        assertFalse(invokeIsRelevant(
                search(),
                "обзор nvidia 5070 Ti",
                "",
                "",
                "http://telegtam.com"
        ));
    }
    @Test
    @DisplayName("Отрицательный тест на игнорирование мусорных слов")
    void shortCommonWordsTest_False() throws NoSuchMethodException {
        assertFalse(invokeIsRelevant(
                search(),
                "Что нового в IT",
                "Что где когда",
                "",
                ""
        ));
    }
}
