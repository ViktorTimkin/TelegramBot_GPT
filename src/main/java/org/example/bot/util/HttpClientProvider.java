package org.example.bot.util;

import okhttp3.OkHttpClient;

import java.util.concurrent.TimeUnit;

/**
 * Единый общий HTTP-клиент для всех сетевых запросов, чтобы избежать дублирования конфигурации.
 * По усмотрению можно добавить перехватчик логов или прокси
 */
public class HttpClientProvider {
    private HttpClientProvider() {} // запрет на создание экземпляров

    public static final OkHttpClient COMMON_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS) // время ожидания TCP соединения
            .readTimeout(20, TimeUnit.SECONDS) // время ожидания чтения после подключения
            .callTimeout(30, TimeUnit.SECONDS) // общее время на общий http вызов, чтобы не зависнуть
            .retryOnConnectionFailure(true) // автоматом повторяет запрос при обрыве
            //Api погоды и google иногда перенаправляют запросы, без этого может упасть при нестабильной сети(301,302)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

}
