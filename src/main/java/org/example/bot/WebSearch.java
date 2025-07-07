package org.example.bot;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import org.json.JSONArray;
import org.json.JSONObject;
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
    private static final String GOOGLE_KEY = ApiConfig.getGoogleKey();
    private static final String GOOGLE_CX = ApiConfig.getGoogleCx();
    private static final String GOOGLE_SEARCH_URL = "https://www.googleapis.com/customsearch/v1";
    private final OkHttpClient okHttpClient;
    private static final Logger logger = LoggerFactory.getLogger(WebSearch.class);

    public WebSearch(BotGPT bot)  {
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);
        okHttpClient = new OkHttpClient.Builder()
                .addInterceptor(loggingInterceptor)
                .build();
    }

    public List<String>search (String query) {
        List<String> result = new ArrayList<>();

        try {
            String encoderQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String url = GOOGLE_SEARCH_URL + "?key=" + GOOGLE_KEY +"&cx=" + GOOGLE_CX + "&q=" + encoderQuery + "&num=4";

            Request request = new Request.Builder().url(url).build();

            try (Response response = okHttpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    logger.warn("Ошибка поиска Google: код {} - {} ",response.code() ,response.message());
                    return List.of("Произошла ошибка при поиске в интернете");
                }

                String body = response.body().string();
                JSONObject json = new JSONObject(body);
                JSONArray items = json.optJSONArray("items");
                if (items.isEmpty()) {
                    return List.of("По запросу ничего не найдено");
                }

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    String title = item.optString("title");
                    String link = item.optString("link");
                    result.add(title + "\n" + link);
                }
            }

        } catch (Exception e) {
            logger.warn("Ошибка при поиске Google", e);
            result.add("Не удалось выполнить поиск.");
        }

        return result;
    }

}
