package org.example.bot.util;

import okhttp3.OkHttpClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Единый общий HTTP-клиент для всех сетевых запросов, чтобы избежать дублирования конфигурации.
 * Чисто для мультимедийных классов: ImageAnalyze, AudioTranscriptions, GoogleWebSearch
 */
public class HttpClientProvider {
    private HttpClientProvider() {} // запрет на создание экземпляров

    public static final OkHttpClient COMMON_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS) // время ожидания TCP соединения
            .readTimeout(20, TimeUnit.SECONDS) // время ожидания чтения после подключения
            .callTimeout(30, TimeUnit.SECONDS) // общее время на общий http вызов, чтобы не зависнуть
            .retryOnConnectionFailure(true) // автоматом повторяет запрос при обрыве
            .build();

    public static final HttpClient JAVA_HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

}
