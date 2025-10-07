package org.example.bot.util;

import okhttp3.OkHttpClient;

import java.util.concurrent.TimeUnit;

public class HttpClients {
    private HttpClients() {} // запрет на создание экземпляров

    public static final OkHttpClient SHARED = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS) // время ожидания TCP соединения
            .readTimeout(20, TimeUnit.SECONDS) // время ожидания чтения после подключения
            .callTimeout(30, TimeUnit.SECONDS) // общее время на общий http вызов, чтобы не зависнуть
            .retryOnConnectionFailure(true) // автоматом повторяет запрос при обрыве
            .build();

}
