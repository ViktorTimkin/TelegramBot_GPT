/*
package org.example.bot.web;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

//Бинг ищет но не может найти нормальный ответ и контекст. Иногда вообще неадекватные ссылки отправляет в OpenAI.
// Запасной, пока не функционирует

public class BingWebSearch {
    private static final Logger logger = LoggerFactory.getLogger(BingWebSearch.class);
    private final String apiKey;
    private final OkHttpClient client;

    public BingWebSearch(String apiKey) {
        this.apiKey = apiKey;
        this.client  = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    */
/**
     * Берёт топ‑3 любых результата по запросу (без дополнительных ограничений по сайту).
     *//*

    public List<SearchResult> search(String query, Category category) {
        try {
            String url = "https://bing23.p.rapidapi.com/v1/web-search"
                    + "?query="    + URLEncoder.encode(query, StandardCharsets.UTF_8)
                    + "&offset=0"
                    + "&count=5"
                    + "&market=ru-RU"
                    + "&safeSearch=Off";

            logger.debug("Bing23 GET: {}", url);

            Request req = new Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("x-rapidapi-key", apiKey)
                    .addHeader("x-rapidapi-host", "bing23.p.rapidapi.com")
                    .build();

            try (Response resp = client.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    logger.error("Ошибка Bing: {} {}", resp.code(), resp.message());
                    return List.of();
                }
                String body = resp.body().string();
                JSONObject json = new JSONObject(body);
                JSONArray arr = json.optJSONArray("results");
                if (arr == null) {
                    logger.warn("Bing вернул пустой results");
                    return List.of();
                }

                List<SearchResult> out = new ArrayList<>();
                for (int i = 0; i < arr.length() && out.size() < 3; i++) {
                    JSONObject it = arr.getJSONObject(i);
                    String title   = it.optString("title");
                    String snippet = it.optString("snippet");
                    String link    = it.optString("url");
                    out.add(new SearchResult(title, link, snippet, snippet));
                }
                logger.debug("В BingWebSearch найдено {} результатов", out.size());
                return out;
            }
        } catch (Exception ex) {
            logger.error("Ошибка в BingWebSearch.search", ex);
            return List.of();
        }
    }
}
*/
