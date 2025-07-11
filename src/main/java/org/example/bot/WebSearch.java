package org.example.bot;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


/**
 * WebSearch - класс отвечающий за поиск актуальной информации через Google
 */
public class WebSearch {
    private static final Logger logger = LoggerFactory.getLogger(WebSearch.class);
    private static final String GOOGLE_SEARCH_URL = "https://www.googleapis.com/customsearch/v1";

    private final String apiKey;
    private final String searchEngineId;

    private final OkHttpClient client;

    public WebSearch(String apiKey, String searchEngineId) {
        this.apiKey = apiKey;
        this.searchEngineId = searchEngineId;
        this.client = new OkHttpClient();
    }

    public List<SearchResult> search(String query) {
        try {
            String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String url = GOOGLE_SEARCH_URL + "?key=" + apiKey
                    + "&cx=" + searchEngineId
                    + "&q=" + encodedQuery
                    + "&num=4"
                    + "&sort=date";

            Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    logger.error("Ошибка при поиске: {}", response);
                    return List.of();
                }

                String body = response.body().string();
                JSONObject json = new JSONObject(body);
                JSONArray items = json.optJSONArray("items");

                if (items == null) return List.of();

                List<SearchResult> results = new ArrayList<>();

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    String title = item.optString("title");
                    String link = item.optString("link");
                    String snippet = item.optString("snippet");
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

    private String fetchMainContent (String url) {
        try {
            Document document = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0")
                    .timeout(5000)
                    .get();
            Element connectRoot = document.selectFirst("main, article"); // eсли есть элемент main или article — берём его
            if (connectRoot == null){
                connectRoot = document.body();
            }
            StringBuilder sb = new StringBuilder();
            for (Element p: connectRoot.select("h1, h2, p, li, strong")){
                String text = p.text().trim();
                if (text.isEmpty()){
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

