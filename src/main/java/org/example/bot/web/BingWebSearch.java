package org.example.bot.web;


import okhttp3.OkHttpClient;
import org.example.bot.config.ApiConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class BingWebSearch {
    private static final Logger logger = LoggerFactory.getLogger(BingWebSearch.class);
    private static final String BING_URL = "https://bing-web-search1.p.rapidapi.com/search";
    private static final String API_KEY = ApiConfig.getBingKey();
    private static final String HOST = ApiConfig.getBingHost();
    private final OkHttpClient okHttpClient = new OkHttpClient();

}
