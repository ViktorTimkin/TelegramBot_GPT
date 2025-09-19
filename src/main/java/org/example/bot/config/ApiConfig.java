package org.example.bot.config;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Класс, который загружает и предоставляет доступ к данным из application-dev.properties
 */

public class ApiConfig {
    private static final Properties properties = new Properties();

    static {
        String profile = System.getProperty("profile", "dev"); // или prod
        String filename = "application-" + profile + ".properties";
        try (InputStream input = ApiConfig.class.getClassLoader().getResourceAsStream(filename)) {
            if (input == null) {
                throw new RuntimeException("Файл конфигурации 'application-dev.properties' не найден в classpath");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new RuntimeException("не удалось загрузить файл конфигурации");
        }
    }

    @NotNull
    public static List<String> getKeyOpenAi() {
        String key = properties.getProperty("openai.api.key", "");
        return Collections.singletonList(key);
    }


    public static String getTokenBot() {
        return properties.getProperty("telegram.bot.token");
    }
    public static String getNameBot() {
        return properties.getProperty("telegram.bot.username");
    }

    public static String getGoogleKey() {
        return properties.getProperty("google.api.key");
    }
    public static String getGoogleCx() {
        return properties.getProperty("google.search.cx");
    }

    public static String getBingKey() { return properties.getProperty("x-rapidapi-key"); }
    public static String getBingHost() { return properties.getProperty("x-rapidapi-host"); }

}
