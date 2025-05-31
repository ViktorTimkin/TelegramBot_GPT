package org.example.bot;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import okhttp3.Response;
import org.json.JSONObject;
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

    public ImageAnalyze(TelegramLongPollingBot bot) {
        this.bot = bot;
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
        return callGPTWithImage(imageData.stream, imageData.filename);

    }

    /**
     * Загружает фотографию с серверов телеграмма по ID, извлечённому из сообщения.
     *
     * @param message - сообщение содержащее изображение
     * @return объект {@link ImageData} содержащий поток изображения и имя файла
     * @throws TelegramApiException - если не удалось получить файл через Telegram API
     * @throws IOException          - сли возникла ошибка при загрузке изображения по URL
     */
    private ImageData downloadPhoto(Message message) throws TelegramApiException, IOException {
        String fileId = extractPhotoFileId(message);
        GetFile getFile = new GetFile(fileId);
        File telegramFile = bot.execute(getFile);

        //теперь нужно получить filePath и обратиться к серверу телеги через url
        String filePath = telegramFile.getFilePath();
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + "/" + filePath;

        String filename = filePath.substring(filePath.lastIndexOf('/') + 1); //имя формируем из пути
        InputStream inputStream = new URL(urlPath).openStream();
        return new ImageData(inputStream, filename);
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
        PhotoSize bestQuality = photo.getLast();
        return bestQuality.getFileId();
    }

    /**
     * Сборка HTTP запроса изображения и отправка его в OpenAI
     *
     * @param stream   - поток изображения
     * @param filename имя файла
     * @return - текстовый ответ от OpenAI
     * @throws IOException - если произошла ошибка при работе с сетью или потоками
     */

    private String callGPTWithImage(InputStream stream, String filename) throws IOException {
        OkHttpClient okHttpClient = new OkHttpClient();
        String mimeType = URLConnection.guessContentTypeFromName(filename);
        if (mimeType == null) {
            mimeType = "image/jpeg";
        }
        try (stream) {
            String base64Image = Base64.getEncoder().encodeToString(stream.readAllBytes());

            String json = """
                    {
                      "model": "gpt-4o",
                      "messages": [
                        {
                          "role": "user",
                          "content": [
                            {
                              "type": "text",
                              "text": "Что изображено на этом фото?"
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
                      "max_tokens": 400
                    }
                    """.formatted(mimeType, base64Image);

            RequestBody body = RequestBody.create(MediaType.get("application/json"), json);
            Request request = new Request.Builder()
                    .url("https://api.openai.com/v1/chat/completions")
                    .addHeader("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().getLast())
                    .post(body)
                    .build();

            try (Response response = okHttpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("Ошибка чата GPT: " + response.code() + " - " + response.message());
                }
                String responseBody = response.body().string();
                JSONObject obj = new JSONObject(responseBody);
                return obj.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content");
            }
        }
    }


    /**
     * Вспомогательный класс для хранения потока и имени файла
     * @param stream - поток данных изображения
     * @param filename - имя файла
     */
    private record ImageData(InputStream stream, String filename) {
    }
}
