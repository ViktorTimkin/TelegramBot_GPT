package org.example.bot;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.FFmpegFrameRecorder;
import org.bytedeco.javacv.Frame;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.UUID;

/**
 * AudioTranscriptions - класс отвечающий за обработку голосовых сообщений пользователя
 */
public class AudioTranscriptions {

    private final TelegramLongPollingBot bot;

    public AudioTranscriptions(TelegramLongPollingBot bot) {
        this.bot = bot;
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);
        OkHttpClient okHttpClient = new OkHttpClient().newBuilder()
                .addInterceptor(loggingInterceptor)
                .build();
    }

    /**
     * Основной метод, обрабатывает голосовое сообщение:
     * загружает голосовое сообщение с телеграмма, переводит в текст и отправляет в OpenAI
     *
     * @param update - сообщение от пользователя
     * @return ответ от OpenAI в текстовом формате
     */
    public String analyzeVoice(Update update) {

    }

    /**
     * Загружает голосовое сообщение с телеграмма по ID, извлечённому из сообщения
     *
     * @param message - голосовое сообщение
     * @return {@link VoiceData} содержащий массив байтов голосового сообщения и имя файла
     * @throws TelegramApiException - если не удалось получить файл через Telegram API
     * @throws IOException          - если возникла ошибка при загрузке изображения по URL
     */
    private VoiceData downloadVoice(Message message) throws TelegramApiException, IOException {
        String fileId = message.getVideo().getFileId();
        GetFile getFile = new GetFile(fileId);
        File file = bot.execute(getFile);

        String filePath = file.getFilePath();
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + filePath;

        String nameFile = UUID.randomUUID() + ".ogg";
        try (InputStream inputStream = new URL(urlPath).openStream()) {
            byte[] bytes = inputStream.readAllBytes();
            return new VoiceData(bytes, nameFile);
        }
    }

    /**
     * Конвертирует файл с расширением .ogg, полученный от телеграмма, в mp3
     *
     * @param oggFile объект {@link VoiceData}, содержащий байты ogg-файла и имя файла
     * @return массив байтов в формате MP3
     * @throws IOException если вдруг возникла ошибка при обработке аудио
     */
    private byte[] convertToMp3(VoiceData oggFile) throws IOException {
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(oggFile.bytes());
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            FFmpegFrameGrabber grabber = new FFmpegFrameGrabber(inputStream);
            grabber.setFormat("ogg");
            grabber.start();

            FFmpegFrameRecorder recorder = new FFmpegFrameRecorder(outputStream, grabber.getAudioChannels());
            recorder.setFormat("mp3");
            // специальный формат для лучшего качества иначе могут быть ошибки
            recorder.setAudioBitrate(128_000);
            recorder.setSampleRate(grabber.getSampleRate());
            recorder.setAudioChannels(grabber.getAudioChannels());

            recorder.start();

            Frame frame;
            while ((frame = grabber.grabSamples()) != null) {
                recorder.recordSamples(frame.samples);
            }
            grabber.stop();
            recorder.stop();

            return outputStream.toByteArray();
        }
    }

    /**
     * Отправляет файл в Whisper API(облачный сервис от OpenAI) и получаем распознанный текст
     *
     * @param mp3File
     * @return
     */
    private String transcribeWithWhisper(byte[] mp3File) {
        MediaType mediaType = MediaType.parse("multipart/form-data");
        //https://api.openai.com/v1/audio/transcriptions

    }


    private record VoiceData(byte[] bytes, String fileName) {
    }
}
