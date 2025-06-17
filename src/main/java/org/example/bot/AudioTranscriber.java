package org.example.bot;

import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.Update;

/**
 * AudioTranscriber - класс отвечающий за обработку голосовых сообщений пользователя
 */
public class AudioTranscriber {

    /**
     * Основной метод, обрабатывает голосовое сообщение:
     * загружает голосовое сообщение с телеграмма, переводит в текст и отправляет в OpenAI
     * @param update - сообщение от пользователя
     * @return ответ от OpenAI в текстовом формате
     */
    public String analyzeVoice (Update update) {

    }

    /**
     * Загружает голосовое сообщение с телеграмма
     * @param update
     * @return
     */
    private File downloadVoice (Update update) {

    }

    /**
     * Конвертирует файл с расширением .ogg, полученный от телеграмма, в mp3
     * @param oggFile - файл голосового сообщения
     * @return
     */
    private File convertToMp3 (File oggFile) {

    }

    /**
     * Отправляет файл в Whisper API(облачный сервис от OpenAI) и получаем распознанный текст
     *
     * @param mp3File
     * @return
     */
    private String transcribeWithWhisper (File mp3File) {

    }

}
