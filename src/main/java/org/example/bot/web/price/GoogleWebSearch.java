package org.example.bot.web.price;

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
import java.util.regex.Pattern;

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
     * Основной метод - выполняет поиск в Google Custom Search по запросу с учётом категории.
     * Автоматически уточняет запрос под нужную категорию и фильтрует нерелевантные результаты.
     *
     * @param query - текст запроса пользователя
     * @param category - категория запроса
     * @return всю информацию трёх первых сайтов
     */
    public List<SearchResult> search(String query, Category category) {
        try {
            String refined = refineQuery(query, category);
            String encodedQuery = URLEncoder.encode(refined, UTF_8);
            String url = GOOGLE_SEARCH_URL
                    + "?key=" + apiKey
                    + "&cx=" + searchEngineId
                    + "&q=" + encodedQuery
                    + "&num=6"; //+ "&sort=date"

            logger.debug("Google URL: {}", url);
            try (Response resp = client.newCall(
                    new Request.Builder().url(url).get().build()
            ).execute()) {

                if (!resp.isSuccessful()) {
                    logger.error("Ошибка при поиске: {} {}", resp.code(), resp.message());
                    return List.of();
                }

                JSONArray items = new JSONObject(resp.body().string())
                        .optJSONArray("items");
                if (items == null) return List.of();

                List<SearchResult> results = new ArrayList<>();
                Pattern validationPattern = getValidationPattern(category);
                for (int i = 0; i < items.length() && results.size() < 3; i++) {
                    JSONObject it = items.getJSONObject(i);
                    String title = it.optString("title");
                    String link = it.optString("link");
                    String snippet = it.optString("snippet");

                    if (!validationPattern.matcher(snippet).find()
                            && !validationPattern.matcher(title).find()) {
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
     * Дополнение к запросу пользователя для каждой категории, для более точного поиска
     * @param query - запрос пользователя
     * @param category - категории поиска в сети
     * @return полный текст запроса
     */
    private String refineQuery(String query, Category category) {
        return switch (category) {
            case PRICE -> query
                    + " цена site:mvideo.ru OR site:ozon.ru OR site:dns-shop.ru " +
                    "OR site:citilink.ru OR site:e-katalog.ru OR site:regard.ru OR site:yandex.market";
            case ROUTE -> query + " платная дорога стоимость расстояние km";
            case NEWS -> query + " новости вчера сегодня за последние 24 часа";
            default -> query;
        };
    }

    /**
     * Возвращает регулярное выражение для фильтрации результатов по типу запроса.
     *
     * @param category - категория запроса
     * @return соответствующий паттерн
     */
    private Pattern getValidationPattern(Category category) {
        return switch (category) {
            case PRICE -> Pattern.compile("(\\d+[\\s\\d]*) ?₽|от \\d+[\\s\\d]*|\\d+[\\s\\d]* руб");
            case ROUTE -> Pattern.compile("(\\d+[\\s\\d]*)\\s*км");
            case NEWS -> Pattern.compile("\\d{1,2}\\s+\\p{L}+\\s+\\d{4}");
            default -> Pattern.compile("\\d+");
        };
    }

    /**
     * Извлекает текстовый контент с веб-страницы.
     * Метод подключается к URL, парсит HTML-документ с помощью Jsoup
     * и пытается найти основной текст страницы.
     * Приоритет отдаётся элементам main и article.
     * Если они отсутствуют, используется весь body документ.
     * Извлекаются только текстовые блоки из тегов: h1, h2, p, li, strong
     * Ограничение: не более 800 символов.
     *
     * @param url - ссылка на HTML-страницу, с которой извлекается текст
     * @return содержимое страницы или пустая строка, если извлечение не удалось
     */
    private String fetchMainContent(String url) {
        try {
/*            Document document = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0")
                    .timeout(5000)
                    .get();*/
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
                if (sb.length() > 800) {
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

