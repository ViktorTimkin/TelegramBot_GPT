package org.example.bot;

import okhttp3.*;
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
 * ImageAnalyze - класс отвечающий за обработку изображений в сообщениях
 */

public class ImageAnalyze {

    private final TelegramLongPollingBot bot;

    public ImageAnalyze(TelegramLongPollingBot bot) {
        this.bot = bot;
    }

    // Общий метод который будет получать фото, (читать?) и отправлять его ИИ.
    public String analyzeImage(Message message) throws TelegramApiException, IOException {
        ImageData imageData = downloadPhotoFromTelegram(message);
        return callGPTWithImage(imageData.stream, imageData.filename);

    }

    // надо получить фото телеграмму\загрузить
    private ImageData downloadPhotoFromTelegram(Message message) throws TelegramApiException, IOException {
        String fileId = extractPhotoFileId(message);
        GetFile getFile = new GetFile(fileId);
        File telegramFile = bot.execute(getFile);

        //Теперь нужно получить filePath и обратиться к серверу телеги через url
        String filePath = telegramFile.getFilePath();
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + "/" + filePath;

        // получаем имя из пути
        String filename = filePath.substring(filePath.lastIndexOf('/') + 1);
        InputStream inputStream = new URL(urlPath).openStream();
        return new ImageData(inputStream, filename);
        //return new URL(urlPath).openStream(); // вариант обработки на лету без сохранения файла поэтому метод возвращает InputStream, а не String

    }

    // метод проверяющий наличие фотки. нужно выявить id файла и предать дальше
    // Похоже при отправке фото телеграмм генерирует несколько версий изображения
    private String extractPhotoFileId(Message message) {
        List<PhotoSize> photo = message.getPhoto();
        if (photo == null || photo.isEmpty()) {
            throw new  IllegalArgumentException ("В сообщении отсутствует фотография.");
        }
        PhotoSize bestQuality = photo.getLast();
        return bestQuality.getFileId();
    }

    // Здесь буду собирать HTTP запрос и передавать стрим в OpenAi
    private String callGPTWithImage(InputStream stream, String filename) throws IOException {
        OkHttpClient okHttpClient = new OkHttpClient();
        String mimeType = URLConnection.guessContentTypeFromName(filename);
        if (mimeType == null) {
            mimeType = "image/jpeg";
        }
        try (stream) { // нужно было закрыть ресурсы
            String base64Image = Base64.getEncoder().encodeToString(stream.readAllBytes());
            String json = """
                {
                  "model": "gpt-4o",
                  "messages": [
                    {
                      "role": "user",
                      "content": [
                        { "type": "text", "text": "Что изображено на этом фото?" },
                        {
                          "type": "image_url",
                          "image_url": {
                            "url": "data:%s;base64,%s"
                          }
                        }
                      ]
                    }
                  ]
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
                    throw new IOException("Ошибка чата GPT" + response);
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

    private record ImageData(InputStream stream, String filename) {
    }
}
