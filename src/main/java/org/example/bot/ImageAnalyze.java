package org.example.bot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.List;

/**
 * ImageAnalyze - класс отвечающий за обработку изображений в сообщениях
 */
public class ImageAnalyze {

    private TelegramLongPollingBot bot;

    public ImageAnalyze() {
        this.bot = bot;
    }

    // Общий метод который будет получать фото, (читать?) и отправлять его ИИ.
    public String analyzeImage(Message message) throws TelegramApiException, IOException {
        InputStream filePath = downloadPhotoFromTelegram(message);
        return callGPTWithImage(filePath);
/*        //Заглушка
        List<PhotoSize> photos = message.getPhoto();
        if (photos != null && !photos.isEmpty()) {
            for (int i = 0; i < photos.size(); i++) {
                PhotoSize p = photos.get(i);
                System.out.println("Photo version " + i + ": fileId = " + p.getFileId() +
                        ", width = " + p.getWidth() +
                        ", height = " + p.getHeight() +
                        ", fileSize = " + p.getFileSize());
            }
            return "Изображение получено, подробности в консоли.";
        } else {
            return "Фото не найдено.";
        }*/

    }
    // метод проверяющий наличие фотки. нужно выявить id файла и предать дальше
    // Похоже при отправке фото телеграмм генерирует несколько версий изображения
    public String extractPhotoFileId(Message message) {
        List<PhotoSize>photo = message.getPhoto();
        PhotoSize bestQuality = photo.getLast();
        return bestQuality.getFileId();
    }

    // надо получить фото телеграмму\загрузить
    public InputStream downloadPhotoFromTelegram(Message message) throws TelegramApiException, IOException {
        String fileId = extractPhotoFileId(message);
        GetFile getFile = new GetFile(fileId);
        File telegramFile = bot.execute(getFile);

        //Теперь нужно получить filePath и обратиться к серверу телеги через url
        String filePath = telegramFile.getFilePath();
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + "/" + filePath;

        return new URL(urlPath).openStream(); // вариант обработки на лету без сохранения файла поэтому метод возвращает InputStream, а не String

    }

    // Здесь буду собирать HTTP запрос и передавать стрим в OpenAi
    public String callGPTWithImage(InputStream stream){

    }

}
