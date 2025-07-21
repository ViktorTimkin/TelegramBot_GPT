package org.example.bot.core;

import org.example.bot.config.ApiConfig;
import org.example.bot.media.AudioTranscriptions;
import org.example.bot.media.ImageAnalyze;
import org.example.bot.web.*;
import org.example.bot.web.price.GoogleWebSearch;
import org.example.bot.web.price.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;

/**
 * Класс отвечает за обработку входящих обновлений от телеграмма:
 * фото, голосовых сообщений и текста.
 */
public class Handlers {

    private final BotGPT bot;
    private final ExecutorService executor;
    private final ImageAnalyze imageAnalyze;
    private final AudioTranscriptions audioTranscriptions;
    private final GoogleWebSearch googleWebSearch;
    //private final BingWebSearch bingWebSearch;
    private static final Logger logger = LoggerFactory.getLogger(Handlers.class);

    public Handlers(BotGPT bot, ExecutorService executor) {
        this.bot = bot;
        this.executor = executor;
        this.imageAnalyze = new ImageAnalyze(bot);
        this.audioTranscriptions = new AudioTranscriptions(bot);
        this.googleWebSearch = new GoogleWebSearch(ApiConfig.getGoogleKey(),ApiConfig.getGoogleCx());
        //this.bingWebSearch = new BingWebSearch(ApiConfig.getBingKey());
    }

    /**
     * Обрабатывает входящее обновление от телеграмма и вызывает соответствующий метод обработки.
     *
     * @param update - объект обновления от телеги
     */
    public void handleUpdate(Update update) {
        if (!update.hasMessage()) return;

        Message message = update.getMessage();
        Long chatId = message.getChatId();

        if (message.hasPhoto()) {
            bot.sendTextMessage(chatId, "Изображение получено. Выполняется анализ...");
            executor.submit(() -> handlePhoto(chatId, message));
        } else if (message.hasVoice()) {
            bot.sendTextMessage(chatId, "Голосовое сообщение получено. Выполняется расшифровка...");
            executor.submit(() -> handleVoice(chatId, update));
        } else if (message.hasText()) {
            executor.submit(() -> handleText(chatId, message.getText()));
        }
    }

    /**
     * Обрабатывает изображение, полученное от пользователя.
     *
     * @param chatId - ID чата
     * @param message - сообщение с фотографией
     */
    private void handlePhoto(Long chatId, Message message) {
        try {
            String result = imageAnalyze.analyzeImage(message);
            bot.sendTextMessage(chatId, result);
        } catch (Exception e) {
            handleError(chatId, e);
        }
    }

    /**
     * Обрабатывает голосовое сообщение: расшифровывает и отправляет в OpenAI.
     *
     * @param chatId - ID чата
     * @param update - сообщение содержащее голос
     */
    private void handleVoice(Long chatId, Update update) {
        try {
            String text = audioTranscriptions.analyzeVoice(update);
            if (text.startsWith("Произошла ошибка") || text.startsWith("Сообщение не содержит")) {
                bot.sendTextMessage(chatId, text);
            } else {
                String response = bot.generateResponse(text);
                bot.sendTextMessage(chatId, response);
            }
        } catch (Exception e) {
            handleError(chatId, e);
        }
    }

    private static final Set<Category> CATEGORY_SET = EnumSet.of(
            Category.PRICE,
            Category.ROUTE,
            Category.NEWS
    );
    /**
     * Обрабатывает текстовое сообщение.
     * @param chatId - ID чата
     * @param text - текст введённый пользователем
     */
    private void handleText(Long chatId, String text) {
        try {
            Category category = RequestClassifier.classify(text);
            if (CATEGORY_SET.contains(category)) {
                List<SearchResult> searchResults = googleWebSearch.search(text, category);
                String result = bot.generateResponseWithSearch(text, searchResults);
                bot.sendTextMessage(chatId, result);
            } else {
                String response = bot.generateResponse(text);
                bot.sendTextMessage(chatId, response);
            }
        } catch (Exception e) {
            handleError(chatId, e);
        }
    }

    /**
     * Обрабатывает ошибку, возникшую во время обработки запроса.
     * Отправляет пользователю сообщение об ошибке и логирует её.
     *
     * @param chatId - ID чата
     * @param e - исключение
     */
    private void handleError(Long chatId, Exception e) {
        bot.sendTextMessage(chatId, "Произошла ошибка. Пожалуйста, попробуйте позже.");
        logger.error("Ошибка при обработке запроса", e);
    }
}
