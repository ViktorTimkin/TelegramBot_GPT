package org.example.bot.web.search;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.example.bot.web.Category;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;


/**
 * GoogleWebSearch - класс отвечающий за поиск актуальной информации через Google
 */
public class GoogleWebSearch {
    private static final Logger logger = LoggerFactory.getLogger(GoogleWebSearch.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.googleapis.com/customsearch/v1";
    private final String apiKey;
    private final String searchEngineId;

    private final OkHttpClient client;

    public GoogleWebSearch(String apiKey, String searchEngineId) {
        this.apiKey = apiKey;
        this.searchEngineId = searchEngineId;
        this.client = new OkHttpClient();
    }

    /**
     * Выполняет поиск в Google Custom Search по запросу пользователя.
     * Результаты фильтруются на основе ключевых слов из запроса
     * с заголовком, сниппетом или ссылкой.
     *
     * @param query - текст запроса пользователя
     * @return список релевантных результатов (максимум 2)
     */
    public List<SearchResult> search(String query) {
        try {
            String encodedQuery = URLEncoder.encode(query, UTF_8);
            String url = GOOGLE_SEARCH_URL
                    + "?key=" + apiKey
                    + "&cx=" + searchEngineId
                    + "&q=" + encodedQuery
                    + "&num=2";

            try (Response response = client.newCall(new Request.Builder().url(url).get().build()).execute()) {
                if (!response.isSuccessful()) {
                    logger.error("Ошибка при поиске: {} {}", response.code(), response.message());
                    return List.of();
                }

                JSONArray items = new JSONObject(response.body().string()).optJSONArray("items");
                if (items == null) return List.of();

                List<SearchResult> results = new ArrayList<>();
                for (int i = 0; i < items.length() && results.size() < 2; i++) {
                    JSONObject it = items.getJSONObject(i);
                    String title = it.optString("title");
                    String link = it.optString("link");
                    String snippet = it.optString("snippet");

                    if (!isRelevant(query, title, snippet, link)) {
                        continue;
                    }

                    String content = fetchMainContent(link);
                    results.add(new SearchResult(title, link, snippet, content));
                }
                return results;
            }
        } catch (Exception e) {
            logger.error("Ошибка во время поиска в Google", e);
            return List.of();
        }
    }

    /**
     * Проверяет, есть ли совпадения между словами из запроса
     * и заголовком, сниппетом или ссылкой.
     */
    private boolean isRelevant(String query, String title, String snippet, String link) {
        String q = query.toLowerCase();
        String t = title.toLowerCase();
        String s = snippet.toLowerCase();
        String l = link.toLowerCase();

        for (String word : q.split("\\s+")) {
            if (word.length() < 3) continue; // игнорируем короткие слова
            if (t.contains(word) || s.contains(word) || l.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Извлекает текстовый контент с веб-страницы.
     * Метод подключается к URL, парсит HTML-документ с помощью Jsoup
     * и пытается найти основной текст страницы.
     * Приоритет - main и article.
     * Если они отсутствуют, используется весь body документ.
     * Извлекаются только текстовые блоки из: h1, h2, p, li, strong
     * Ограничение: не более 800 символов.
     *
     * @param url - ссылка на HTML-страницу, с которой извлекается текст
     * @return содержимое страницы или пустая строка, если извлечение не удалось
     */
    private String fetchMainContent(String url) {
        try {
            Document document = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36")
                    .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                    .referrer("https://www.google.com")
                    .timeout(10_000)
                    .get();
            Element connectRoot = document.selectFirst("main, article"); // eсли есть элемент main или article — берём его
            if (connectRoot == null) {
                connectRoot = document.body();
            }
            StringBuilder sb = new StringBuilder();
            for (Element p : connectRoot.select("h1, h2, p, li, strong")) {
                String text = p.text().trim();
                if (text.isEmpty()) {
                    continue;
                }
                sb.append(text).append("\n\n");
                if (sb.length() > 500) {
                    break;
                }
            }
            return sb.toString().trim();
        } catch (Exception e) {
            logger.warn("Не удалось спарсить контент из {}", url, e);
            return "";
        }
    }
}

