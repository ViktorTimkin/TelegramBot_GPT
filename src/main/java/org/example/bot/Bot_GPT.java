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

public class Bot_GPT extends TelegramLongPollingBot {

    private final OpenAiClient openAiClient = OpenAiClient.builder()
            .apiKey(ApiConfig.getKeyOpenAi())
            .build();
    private final Logger logger = LoggerFactory.getLogger(Bot_GPT.class);

    @Override
    public String getBotUsername() {
        return ApiConfig.getNameBot();
    }

    @Override
    public String getBotToken() {
        return ApiConfig.getTokenBot();
    }

    // Метод, отвечающий за отправку сообщений
    public void sendTextMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            logger.error("Ошибка при отправке сообщения в Telegram", e);
        }
    }

    // Метод для обработки ошибок
    public void handleError(Long chatId, Exception e) {
        sendTextMessage(chatId, "Произошла ошибка при взаимодействии с ChatGPT. Пожалуйста, попробуйте еще раз позже.");
        logger.error("Ошибка: ", e);
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            Long chatId = update.getMessage().getChatId();
            String chatText = update.getMessage().getText();
            try {
                sendTextMessage(chatId, generateResponse(chatText));
            } catch (Exception e) {
                handleError(chatId, e);
            }
        }
    }

    // Метод, отвечающий за генерацию ответов
    public String generateResponse(String userText) {
        try {
            // Создаём сообщение пользователя
            Message userMessage = Message.builder()
                    .role(BaseMessage.Role.USER)
                    .content(userText)
                    .build();

            // Создаём запрос
            ChatCompletion request = ChatCompletion.builder()
                    .model("gpt-4o") //  //gpt-4o-mini
                    .messages(Collections.singletonList(userMessage))
                    .maxTokens(400)
                    .build();

            // Отправляем запрос и получаем ответ
            ChatCompletionResponse response = openAiClient.chatCompletion(request);
            return response.getChoices().getFirst().getMessage().getContent();
        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API", e);
            return "Произошла ошибка при взаимодействии с OpenAI либо бот отключен";
        }
    }
}
