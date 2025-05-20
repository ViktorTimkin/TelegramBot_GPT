package org.example.bot;

import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;

/**
 * ImageAnalyze - класс отвечающий за обработку изображений в сообщениях
 */
public class ImageAnalyze {

    // Общий метод который будет получать фото, (читать?) и отправлять его ИИ.
    public String analyzeImage(Message message) {

        //Заглушка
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
        }

    }
    // метод проверяющий наличие фотки. нужно выявить id файла и предать дальше
    // Похоже при отправке фото телеграмм генерирует несколько версий изображения
    public String extractPhotoFileId(Message message) {
        List<PhotoSize>photo = message.getPhoto();
        PhotoSize bestQuality = photo.getLast();
        return bestQuality.getFileId();
    }

/*    // надо получить фото телеграмму\загрузить
    public String downloadPhotoFromTelegram(Message message) {

    }

    // Метод который будет отправлять полученное изображение ИИ
    public String callGPTWithImage(String imagePath){

    }*/

}
