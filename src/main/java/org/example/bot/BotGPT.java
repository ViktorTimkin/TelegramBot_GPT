package org.example.bot;
import com.unfbx.chatgpt.OpenAiClient;
import com.unfbx.chatgpt.entity.chat.BaseMessage;
import com.unfbx.chatgpt.entity.chat.ChatCompletion;
import com.unfbx.chatgpt.entity.chat.ChatCompletionResponse;

import com.unfbx.chatgpt.entity.chat.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Основной класс обрабатывающий сообщения пользователей и возвращающий сгенерированные ответы от OpenAI
 */
public class BotGPT extends TelegramLongPollingBot {

    private final OpenAiClient openAiClient = OpenAiClient.builder()
            .apiKey(ApiConfig.getKeyOpenAi())
            .build();
    private final Logger logger = LoggerFactory.getLogger(BotGPT.class);

    @Override
    public String getBotUsername() {
        return ApiConfig.getNameBot();
    }

    @Override
    public String getBotToken() {
        return ApiConfig.getTokenBot();
    }


    /**
     * Обработчик входящих обновлений от телеги
     * @param update - объект обновления, который содержит сообщение пользователя
     */
    @Override
    public void onUpdateReceived(Update update) {
        ExecutorService executorService = Executors.newFixedThreadPool(4);
        ImageAnalyze image = new ImageAnalyze(this);

        if (update.hasMessage()) {
            org.telegram.telegrambots.meta.api.objects.Message message = update.getMessage();
            Long chatId = message.getChatId();
            if (update.hasMessage()){
                sendTextMessage(chatId, generateResponse(message.getText()));
            }
            if (update.getMessage().hasPhoto()) {
                System.out.println("PHOTO DEBUG: " + message.getPhoto());
                // сначала надо отправить сообщение чтобы выйграть время
                sendTextMessage(chatId, "Изображение получено. Выполняется анализ...");

                // нужно запустить параллельно отдельный поток?
                // несколько потоков?
                executorService.submit(() -> {
                    try {
                        String result = image.analyzeImage(update.getMessage());
                        sendTextMessage(chatId, generateResponse(result));
                    } catch (Exception e) {
                        handleError(chatId, e);
                    }
                });
            }
        }

    }

    /**
     * Метод отвечающий за отправку сообщений в телегу
     * @param chatId - идентификатор чата
     * @param text - текст сообщения
     */
    public void sendTextMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        message.setParseMode("Markdown");

        try {
            execute(message);
        } catch (TelegramApiException e) {
            logger.error("Ошибка при отправке сообщения в Telegram", e);
        }
    }

    /**
     * Метод для обработки ошибок
     *
     * @param chatId - идентификатор чата
     * @param e - исключение вызывающее ошибку
     */
    public void handleError(Long chatId, Exception e) {
        sendTextMessage(chatId, "Произошла ошибка при взаимодействии с ChatGPT. Пожалуйста, попробуйте еще раз позже.");
        logger.error("Ошибка: ", e);
    }

    /**
     * Метод, отвечающий за генерацию ответов
     *
     * @param userText - сообщение от пользователя
     * @return возвращает сгенерированный ответ
     */
    public String generateResponse(String userText) {
        try {
            Message userMessage = Message.builder()
                    .role(BaseMessage.Role.USER)
                    .content(userText) // + "≤400 токенов"
                    .build();

            ChatCompletion request = ChatCompletion.builder()
                    .model("gpt-4o") //gpt-4o-mini? или gpt-4.5?
                    .messages(Collections.singletonList(userMessage))
                    //.maxTokens(400)
                    .build();

            ChatCompletionResponse response = openAiClient.chatCompletion(request);
            return response.getChoices().getFirst().getMessage().getContent();
        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API", e);
            return "Произошла ошибка при взаимодействии с OpenAI либо бот отключен";
        }
    }
}
