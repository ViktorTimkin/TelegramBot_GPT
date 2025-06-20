package org.example.bot;


import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.Base64;
import java.util.List;

/**
 * Класс отвечает за обработку фото/изображений, полученных от пользователей в Telegram.
 * Полученные изображения отправляются на анализ в OpenAI.
 */

public class ImageAnalyze {

    private final TelegramLongPollingBot bot;
    private final Logger log = LoggerFactory.getLogger(ImageAnalyze.class);
    private final OkHttpClient okHttpClient;

    public ImageAnalyze(TelegramLongPollingBot bot) {
        this.bot = bot;
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(HttpLoggingInterceptor.Level.BASIC); //BODY

        this.okHttpClient = new OkHttpClient.Builder()
                .addInterceptor(logging)
                .build();
    }

    /**
     * Основной метод обрабатывает сообщение с изображением:
     * загружает фото с серверов телеграмма и отправляет его в OpenAI.
     *
     * @param message - сообщение содержащее изображение
     * @return ответ от OpenAI в текстовом формате
     * @throws TelegramApiException - если произошла ошибка при работе с Telegram API
     * @throws IOException          - если произошла ошибка при загрузке изображения или отправке запроса в OpenAI
     */
    public String analyzeImage(Message message) throws TelegramApiException, IOException {
        ImageData imageData = downloadPhoto(message);
        String userText = message.getCaption();
        if (userText == null || userText.isBlank()) {
            userText = "Что на фото?";
        }
        return sendToOpenAIImage(imageData.bytes, imageData.filename, userText);
    }

    /**
     * Загружает фотографию с серверов телеграмма по ID, извлечённому из сообщения.
     *
     * @param message - сообщение содержащее изображение
     * @return объект {@link ImageData} содержащий массив байтов изображения и имя файла
     * @throws TelegramApiException - если не удалось получить файл через Telegram API
     * @throws IOException          - если возникла ошибка при загрузке изображения по URL
     */
    private ImageData downloadPhoto(Message message) throws TelegramApiException, IOException {
        String fileId = extractPhotoFileId(message);
        GetFile getFile = new GetFile(fileId);
        File telegramFile = bot.execute(getFile);

        //теперь нужно получить filePath и обратиться к серверу телеги через url
        String filePath = telegramFile.getFilePath();

        // может поменять на рандом?
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + "/" + filePath;

        String filename = filePath.substring(filePath.lastIndexOf('/') + 1); //имя формируем из пути
        try (InputStream inputStream = new URL(urlPath).openStream()) {
            byte[] imageByte = inputStream.readAllBytes();
            return new ImageData(imageByte, filename);
        }
    }

    /**
     * Вспомогательный метод для downloadPhoto выявляющий id наиболее качественной
     * версии изображения из сообщения
     *
     * @param message - сообщение телеграмма
     * @return - id варианта фото
     * @throws IllegalArgumentException - если фотография в сообщении отсутствует
     */
    private String extractPhotoFileId(Message message) {
        List<PhotoSize> photo = message.getPhoto();
        if (photo == null || photo.isEmpty()) {
            throw new IllegalArgumentException("В сообщении отсутствует фотография.");
        }
        PhotoSize photoSize;
        if (photo.size() >= 2) {
            photoSize = photo.get(photo.size() - 2);// берём предпоследний вариант для экономии токенов
        } else {
            photoSize = photo.getFirst(); // берём единственный вариант, если всего один
        }
        return photoSize.getFileId();
    }

    /**
     * Сборка HTTP запроса изображения и отправка его в OpenAI
     *
     * @param imageBytes - массив байтов изображения
     * @param filename   имя файла
     * @return - текстовый ответ от OpenAI
     * @throws IOException - если произошла ошибка при работе с сетью или потоками
     */
    private String sendToOpenAIImage(byte[] imageBytes, String filename, String userText) throws IOException {
        MediaType mediaType = MediaType.parse("application/json");

        String mimeType = URLConnection.guessContentTypeFromName(filename);
        if (mimeType == null) {
            mimeType = "image/jpeg";
            log.warn("Не удалось определить MIME тип по имени файла '{}', используем jpeg/png по умолчанию", filename);
        }

        String base64Image = Base64.getEncoder().encodeToString(imageBytes);

        String json = """
                {
                  "model": "gpt-4o",
                  "messages": [
                    {
                      "role": "user",
                      "content": [
                        {
                          "type": "text",
                          "text": "%s"
                        },
                        {
                          "type": "image_url",
                          "image_url": {
                            "url": "data:%s;base64,%s"
                          }
                        }
                      ]
                    }
                  ],
                  "max_tokens": 1000
                }
                """.formatted(escapeJson(userText), mimeType, base64Image);

        log.info("OpenAI JSON: {}", json);

        RequestBody body = RequestBody.create(mediaType, json);
        Request request = new Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().getLast())
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        try (Response response = okHttpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Ошибка чата GPT: " + response.code() + " - " + response.message());
            }
            String responseBody = response.body().string();
            JSONObject obj = new JSONObject(responseBody);

            String content = obj.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");

            log.info("Успешный ответ от OpenAI");
            return content;
        }
    }

    /**
     * Защита от спецсимволов.
     * @param text - текст от пользователя
     * @return - возвращает чисты текст
     */
    private String escapeJson(String text) {
        return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * Вспомогательный класс для хранения потока и имени файла
     *
     * @param bytes    - массив байтов изображения
     * @param filename - имя файла
     */
    private record ImageData(byte[] bytes, String filename) {
    }
}
