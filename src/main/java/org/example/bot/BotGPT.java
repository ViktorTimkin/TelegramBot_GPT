package org.example.bot;

import com.unfbx.chatgpt.OpenAiClient;
import com.unfbx.chatgpt.entity.chat.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;


/**
 * Главный класс телеграмм бота на основе TelegramLongPollingBot.
 * Отвечает за получение обновлений от телеги, отправку текстовых сообщений и генерацию ответов от OpenAI.
 */
public class BotGPT extends TelegramLongPollingBot {

    private final OpenAiClient openAiClient = OpenAiClient.builder()
            .apiKey(ApiConfig.getKeyOpenAi())
            .build();
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handlers handlers = new Handlers(this, executor);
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
     * Метод, вызываемый телеграммным API при получении нового обновления.
     * Вся обработка в классе {@link Handlers}.
     *
     * @param update - объект обновления от телеги
     */
    @Override
    public void onUpdateReceived(Update update) {
        handlers.handleUpdate(update);
    }

    /**
     * Отправляет текстовое сообщение в чат.
     *
     * @param chatId - идентификатор чата
     * @param text - текст, который нужно отправить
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
     * Отправляет запрос к OpenAI на генерацию текста и возвращает ответ.
     *
     * @param userText - текст пользователя
     * @return ответ сгенерированный OpenAI;
     */
    public String generateResponse(String userText) {
        try {
            Message userMessage = Message.builder()
                    .role(BaseMessage.Role.USER)
                    .content(userText)
                    .build();

            ChatCompletion request = ChatCompletion.builder()
                    .model("gpt-4o")
                    .messages(Collections.singletonList(userMessage))
                    .build();

            logger.info("Запрос к OpenAI: {}", request);

            ChatCompletionResponse response = openAiClient.chatCompletion(request);
            return response.getChoices().getFirst().getMessage().getContent();
        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API", e);
            return "Произошла ошибка при взаимодействии с OpenAI либо бот отключен.";
        }
    }

    public String generateResponseWithSearch(String userText, List<SearchResult> searchResults) {
        try {
            String searchContext = "Вот результаты поиска, используй их при формировании ответа на запрос пользователя:\n\n" +
                    searchResults.stream()
                            .map(r -> "- " + r.title() + "\n" + r.snippet() + "\n" + r.link())
                            .collect(Collectors.joining("\n\n")) +
                    "\n\nОтветь на вопрос пользователя, используя приведённую информацию.";

            Message userMessage = Message.builder()
                    .role(BaseMessage.Role.USER)
                    .content(userText + "\n\n" + searchContext)
                    .build();

            ChatCompletion request = ChatCompletion.builder()
                    .model("gpt-4o")
                    .messages(List.of(userMessage))
                    .build();

            logger.info("Запрос: {}", request);

            ChatCompletionResponse response = openAiClient.chatCompletion(request);
            return response.getChoices().getFirst().getMessage().getContent();

        } catch (Exception e) {
            logger.error("Ошибка при генерации ответа с поиском", e);
            return "Не удалось сформировать ответ. Попробуйте позже.";
        }
    }

}
