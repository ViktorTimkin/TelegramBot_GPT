package org.example.bot.media;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import okhttp3.Response;
import okhttp3.MultipartBody;
import okhttp3.logging.HttpLoggingInterceptor;
import org.bytedeco.ffmpeg.global.avcodec;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.FFmpegFrameRecorder;
import org.bytedeco.javacv.Frame;
import org.example.bot.config.ApiConfig;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.UUID;

/**
 * AudioTranscriptions - класс отвечающий за обработку голосовых сообщений пользователя
 */
public class AudioTranscriptions {

    private static final Logger logger = LoggerFactory.getLogger(AudioTranscriptions.class);

    private final TelegramLongPollingBot bot;
    private final OkHttpClient okHttpClient;

    public AudioTranscriptions(TelegramLongPollingBot bot) {
        this.bot = bot;
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);
        okHttpClient = new OkHttpClient.Builder()
                .addInterceptor(loggingInterceptor)
                .build();
    }

    /**
     * Основной метод. Обрабатывает голосовое сообщение:
     * загружает, конвертирует в mp3, отправляет в Whisper и получает текст.
     *
     * @param update - объект от телеграмма
     * @return распознанный текст или сообщение об ошибке
     */
    public String analyzeVoice(Update update) {
        try {
            if (!update.hasMessage() || !update.getMessage().hasVoice()) {
                return "Сообщение не содержит голосового сообщения.";
            }

            Message message = update.getMessage();
            VoiceData oggData = downloadVoice(message);

            byte[] mp3Data = convertToMp3(oggData);

            return transcribeWithWhisper(mp3Data, oggData.fileName().replace(".ogg", ".mp3"));

        } catch (Exception e) {
            logger.error("Ошибка при обработке голосового сообщения", e);
            return "Произошла ошибка при обработке голосового сообщения.";
        }
    }

    /**
     * Загружает голосовое сообщение с телеграмма по ID, извлечённому из сообщения
     *
     * @param message - голосовое сообщение
     * @return {@link VoiceData} содержащий массив байтов голосового сообщения и имя файла
     * @throws TelegramApiException - если не удалось получить файл через Telegram API
     * @throws IOException          - если возникла ошибка при загрузке голосового сообщения
     */
    private VoiceData downloadVoice(Message message) throws TelegramApiException, IOException {
        String fileId = message.getVoice().getFileId();
        GetFile getFile = new GetFile(fileId);
        File file = bot.execute(getFile);

        String filePath = file.getFilePath();
        String urlPath = "https://api.telegram.org/file/bot" + ApiConfig.getTokenBot() + "/" + filePath;
        String nameFile = UUID.randomUUID() + ".ogg";

        try (InputStream inputStream = new URL(urlPath).openStream();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            inputStream.transferTo(baos);
            return new VoiceData(baos.toByteArray(), nameFile);
        }
    }

    /**
     * Конвертирует OGG (в памяти) в MP3 (в памяти) и возвращает массив байтов MP3.
     *
     * @param oggData - объект {@link VoiceData}, содержащий байты ogg файла и имя
     * @return массив байтов в формате MP3
     * @throws Exception - если вдруг возникла ошибка при обработке аудио
     */
    private byte[] convertToMp3(VoiceData oggData) throws Exception {
        FFmpegFrameGrabber grabber = null;
        FFmpegFrameRecorder recorder = null;

        try (ByteArrayInputStream bais = new ByteArrayInputStream(oggData.bytes());
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            grabber = new FFmpegFrameGrabber(bais);
            // формат .ogg обычно Opus/OGG; явное указание помогает
            grabber.setFormat("ogg");
            grabber.start();

            recorder = new FFmpegFrameRecorder(baos, grabber.getAudioChannels());
            recorder.setFormat("mp3");
            recorder.setAudioCodec(avcodec.AV_CODEC_ID_MP3);
            recorder.setSampleRate(grabber.getSampleRate());
            recorder.setAudioChannels(grabber.getAudioChannels());
            recorder.setAudioBitrate(128_000);
            recorder.start();

            Frame frame;
            while ((frame = grabber.grabSamples()) != null) {
                recorder.recordSamples(frame.samples);
            }

            // не закрываем здесь — закроем в finally (но можно вернуть байты сейчас)
            return baos.toByteArray();

        } finally {
            if (recorder != null) {
                try {
                    recorder.stop();
                    recorder.release();
                } catch (Exception ex) {
                    logger.warn("Ошибка при закрытии recorder", ex);
                }
            }
            if (grabber != null) {
                try {
                    grabber.stop();
                    grabber.release();
                } catch (Exception ex) {
                    logger.warn("Ошибка при закрытии grabber", ex);
                }
            }
        }
    }

    /**
     * Отправляет mp3 файл в OpenAI Whisper API и получает распознанный текст.
     *
     * @param mp3File  - массив байтов mp3 файла
     * @param filename - имя файла
     * @return распознанный текст
     * @throws IOException - при проблемах с сетью или API
     */
    private String transcribeWithWhisper(byte[] mp3File, String filename) throws IOException {
        MediaType mediaTypeMp3 = MediaType.parse("audio/mpeg");
        RequestBody body = RequestBody.create(mp3File, mediaTypeMp3);

        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", filename, body)
                .addFormDataPart("model", "whisper-1")
                .addFormDataPart("language", "ru") // жёсткое определение языка, можно убрать если будут проблемы
                .addFormDataPart("response_format", "json")
                .build();

        Request request = new Request.Builder()
                .url("https://api.openai.com/v1/audio/transcriptions")
                .addHeader("Authorization", "Bearer " + ApiConfig.getKeyOpenAi().get(0))
                .post(requestBody)
                .build();

        try (Response response = okHttpClient.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : null;

            if (!response.isSuccessful()) {
                logger.warn("Whisper API returned {}: {}", response.code(), responseBody);
                return "Whisper API вернул ошибку: " + response.code();
            }
            if (responseBody == null || responseBody.isEmpty()) {
                return "Whisper API вернул пустой ответ.";
            }

            JSONObject obj = new JSONObject(responseBody);
            return obj.optString("text", "");
        }
    }

    private record VoiceData(byte[] bytes, String fileName) {
    }
}
