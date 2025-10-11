package org.example.bot.core;

import org.example.bot.config.ApiConfig;
import org.example.bot.exception.OpenAiServiceException;
import org.example.bot.media.AudioTranscriptions;
import org.example.bot.media.ImageAnalyze;
import org.example.bot.web.*;
import org.example.bot.web.search.GoogleWebSearch;
import org.example.bot.web.search.SearchResult;
import org.example.bot.web.weather.WeatherLocationExtractor;
import org.example.bot.web.weather.WeatherPeriod;
import org.example.bot.web.weather.WeatherRequest;
import org.example.bot.web.weather.WeatherService;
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
    private final WeatherService weatherService;
    private final WeatherLocationExtractor extractor;
    private static final Logger logger = LoggerFactory.getLogger(Handlers.class);

    public Handlers(BotGPT bot, ExecutorService executor) {
        this.bot = bot;
        this.executor = executor;
        this.imageAnalyze = new ImageAnalyze(bot);
        this.audioTranscriptions = new AudioTranscriptions(bot);
        this.googleWebSearch = new GoogleWebSearch(ApiConfig.getGoogleKey(), ApiConfig.getGoogleCx());
        this.weatherService = new WeatherService();
        this.extractor = new WeatherLocationExtractor();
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
            Message waiting = bot.sentThinking(chatId, "📷 Изображение получено. Выполняется анализ...");
            executor.submit(() -> handlePhoto(chatId, message, waiting));
        } else if (message.hasVoice()) {
            Message waiting = bot.sentThinking(chatId, "🎤 Голосовое сообщение получено. Выполняется расшифровка...");
            executor.submit(() -> handleVoice(chatId, update, waiting));
        } else if (message.hasText()) {
            Message waiting = bot.sentThinking(chatId, "⌛ Думаю над ответом…");
            executor.submit(() -> handleText(chatId, message.getText(), waiting));
        }
    }

    /**
     * Обрабатывает изображение, полученное от пользователя.
     *
     * @param chatId  - ID чата
     * @param message - сообщение с фотографией
     */
    private void handlePhoto(Long chatId, Message message, Message waiting) {
        try {
            String result = imageAnalyze.analyzeImage(message);
            if (waiting != null) {
                bot.editTextMessage(chatId, result, waiting.getMessageId());
            }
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
    private void handleVoice(Long chatId, Update update, Message waiting) {
        try {
            String text = audioTranscriptions.analyzeVoice(update);
            if (text.startsWith("Произошла ошибка") || text.startsWith("Сообщение не содержит")) {
                bot.sendTextMessage(chatId, text);
                return;
            }
            if (waiting != null) { //сначала редактируем на текст расшифровки
                bot.editTextMessage(chatId, "📝 Расшифровка: " + text, waiting.getMessageId());
            }

            // специально для погоды
            Category category = RequestClassifier.classify(text);
            if (category == Category.WEATHER) {
                handleText(chatId, text, waiting);
                return;
            }
            if (category == Category.ACTUAL_SEARCH) {
                List<SearchResult> searchResults = googleWebSearch.search(text);
                String result = bot.generateResponseWithSearch(text, searchResults);
                bot.editTextMessage(chatId, result, waiting.getMessageId());
                return;
            }

            //дальше обычный текстовый запрос
            String response = bot.generateResponse(text);
            if (waiting != null) { //затем просим гпт дать ответ и снова редактируем
                bot.editTextMessage(chatId, response, waiting.getMessageId());
            }

        } catch (Exception e) {
            handleError(chatId, e);
        }
    }

    /**
     * Обрабатывает текстовое сообщение.
     *
     * @param chatId - ID чата
     * @param text   - текст введённый пользователем
     */
    private void handleText(Long chatId, String text, Message waiting) {
        try {
            Category category = RequestClassifier.classify(text);
            if (category == Category.WEATHER) {
                executor.submit(() -> {
                    try {
                        // извлекаем название населённого пункта через GPT
                        WeatherRequest request = extractor.extractLocation(text);
                        if (request.location() == null || request.location().isBlank()) {
                            bot.editTextMessage(chatId,
                                    "Не удалось определить населённый пункт.",
                                    waiting.getMessageId());
                            return;
                        }
                        WeatherPeriod period = detectWeatherPeriod(text);
                        // получаем прогноз
                        String rawForecastJson = weatherService.getWeatherForecast(request.location(), period);
                        if (rawForecastJson == null || rawForecastJson.isBlank()) {
                            bot.editTextMessage(chatId,
                                    "Не удалось получить прогноз погоды для " + request.location(),
                                    waiting.getMessageId());
                            return;
                        }
                        // передаём данные в OpenAi
                        String prettyForecast = bot.generateWeatherResponse(request.location(), rawForecastJson);
                        if (prettyForecast == null || prettyForecast.isBlank()) {
                            prettyForecast = "Не удалось сформировать ответ о погоде для " + request.location();
                        }
                        // отправляем результат пользователю
                        bot.editTextMessage(chatId, prettyForecast, waiting.getMessageId());
                    } catch (Exception e) {
                        handleError(chatId, e);
                    }
                });
                // Гуглить
            } else if (category == Category.ACTUAL_SEARCH) {
                List<SearchResult> searchResults = googleWebSearch.search(text);
                String result = bot.generateResponseWithSearch(text, searchResults);
                bot.editTextMessage(chatId, result, waiting.getMessageId());
            } else {
                String response = bot.generateResponse(text);
                bot.editTextMessage(chatId, response, waiting.getMessageId());
            }
        } catch (Exception e) {
            handleError(chatId, e);
        }
    }

    private WeatherPeriod detectWeatherPeriod(String text) {
        String lower = text.toLowerCase();

        if (lower.contains("сегодня")) {
            return WeatherPeriod.TODAY;
        }
        if (lower.contains("завтра")) {
            return WeatherPeriod.TOMORROW;
        }
        if (lower.contains("неделя") || lower.contains("на неделю") || lower.contains("на выходные")) {
            return WeatherPeriod.THIS_WEEK;
        }
        return WeatherPeriod.THIS_WEEK; // По умолчанию
    }


    /**
     * Обрабатывает ошибку, возникшую во время обработки запроса.
     * В зависимости от типа ошибки возвращает пользователю разные сообщения.
     *
     * @param chatId - ID чата
     * @param e      - исключение
     */
    private void handleError(Long chatId, Exception e) {
        if (e instanceof OpenAiServiceException) {
            // Ошибка связана с OpenAI
            logger.warn("Проблема с OpenAI API: {}", e.getMessage());
            bot.sendTextMessage(chatId, "Сейчас не удаётся получить ответ от OpenAI. Попробуйте чуть позже");
        } else {
            // любая другая ошибка (внутренние баги, неожиданные исключения)
            logger.error("Неожиданная ошибка при обработке запроса", e);
            bot.sendTextMessage(chatId,
                    "Произошла внутренняя ошибка. Попробуйте позже.");
        }
    }
}
