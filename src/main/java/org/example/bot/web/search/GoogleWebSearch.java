package org.example.bot.web.search;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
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
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.example.bot.util.HttpClientProvider.COMMON_HTTP_CLIENT;


/**
 * GoogleWebSearch - класс отвечающий за поиск актуальной информации через Google
 */
public class GoogleWebSearch {
    private static final Logger logger = LoggerFactory.getLogger(GoogleWebSearch.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.googleapis.com/customsearch/v1";
    private final String apiKey;
    private final String searchEngineId;
    private static final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final OkHttpClient okHttpClient;

    public GoogleWebSearch(String apiKey, String searchEngineId) {
        this.apiKey = apiKey;
        this.searchEngineId = searchEngineId;
        this.okHttpClient = COMMON_HTTP_CLIENT;
    }

    // Для тестов
    public GoogleWebSearch(String apiKey, String searchEngineId, OkHttpClient okHttpClient) {
        this.apiKey = apiKey;
        this.searchEngineId = searchEngineId;
        this.okHttpClient = okHttpClient;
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
                    + "&num=5";

            try (Response response = okHttpClient.newCall(new Request.Builder().url(url).get().build()).execute()) {
                if (!response.isSuccessful()) {
                    logger.error("Ошибка при поиске: {} {}", response.code(), response.message());
                    return List.of();
                }

                JSONArray items = new JSONObject(response.body().string()).optJSONArray("items");
                if (items == null) return List.of();

                List<CompletableFuture<SearchResult>> futures = new ArrayList<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.getJSONObject(i);
                    String title = it.optString("title");
                    String link = it.optString("link");
                    String snippet = it.optString("snippet");

                    if (!isRelevant(query, title, snippet, link)) {
                        continue;
                    }
                    // асинхронно?
                    futures.add(CompletableFuture.supplyAsync(() ->
                    {
                        String content = fetchMainContent(link);
                        if (isContentUseful(query, content)) {
                            return new SearchResult(title, link, snippet, content);
                        }
                        return null;
                    }, executor));
                }
                // надо собрать результаты
                return futures.stream()
                        .map(CompletableFuture::join)
                        .filter(Objects::nonNull)
                        .limit(2)
                        .toList();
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
            if (isIgnoredWord(word)) continue;
            if (t.contains(word) || s.contains(word) || l.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private boolean isContentUseful(String query, String content) {
        if (content == null || content.isEmpty()) {
            return false;
        }
        String[] words = query.toLowerCase().split("\\s+");
        int total = 0, hits = 0;
        for(String w: words){
            if (isIgnoredWord(w) || w.length() < 3) {
                continue;
            }
            total++;
            if (content.contains(w)) {
                hits++;
            }
        }
        return total > 0 && (hits / (double) total) >= 0.3;
    }

    private boolean isIgnoredWord(String word) {
        return Set.of("когда", "где", "что", "как", "это", "в", "на", "из", "о", "и", "или", "для", "по").contains(word);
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

