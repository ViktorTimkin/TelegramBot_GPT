package org.example.bot;


import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.service.OpenAiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.time.Duration;
import java.util.List;


public class Bot_GPT extends TelegramLongPollingBot {

    private final OpenAiService openAiService = new OpenAiService(ApiConfig.getKeyOpenAi(), Duration.ofSeconds(30));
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
            List<ChatMessage> chatMessages = List.of(
                    new ChatMessage("user", userText)
            ); // "Ответ не более 350 токенов." +
            ChatCompletionRequest request = ChatCompletionRequest.builder()
                    .model("gpt-4o-mini") //gpt-4  // gpt-3.5-turbo-0125 // //gpt-4o
                    .messages(chatMessages)
                    .maxTokens(400)
                    .build();
            return openAiService.createChatCompletion(request).getChoices().getFirst().getMessage().getContent();
        } catch (Exception e) {
            logger.error("Ошибка при вызове OpenAI API", e); //
            return "Произошла ошибка при взаимодействии с OpenAI либо бот отключен";
        }
    }
}

