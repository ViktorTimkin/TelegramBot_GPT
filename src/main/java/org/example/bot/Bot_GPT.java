package org.example.bot;

import com.cjcrafter.openai.OpenAI;
import com.cjcrafter.openai.chat.ChatMessage;
import com.cjcrafter.openai.chat.ChatRequest;
import com.cjcrafter.openai.exception.OpenAIError;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.List;

public class Bot_GPT extends TelegramLongPollingBot {
	private final OpenAI openAI = new OpenAI(ApiConfig.getKeyOpenAi());
	@Override
	public String getBotToken() {
		return ApiConfig.getTokenBot();
	}
	@Override
	public String getBotUsername() {
		return ApiConfig.getNameBot();
	}
	@Override
	public void onUpdateReceived(Update update) {
		if (update.hasMessage() && update.getMessage().hasText()) { // нужно проверить есть ли сообщение
			Long chatId = update.getMessage().getChatId();
			String chatText = update.getMessage().getText();
			try {
				sendTextMessage(chatId, generateResponse(chatText));
			} catch (OpenAIError e) {
				handleError(chatId, e);
			}

		}
	}
	// метод отвечающий за генерацию ответов
    public String generateResponse (String userText) throws OpenAIError {
		// это сообщение будет хранить системное сообщение и сообщение юзера
		List<ChatMessage> chatMessages = List.of(
				ChatMessage.toSystemMessage("Задай вопрос"),
				ChatMessage.toUserMessage(userText)
		);
		// запрос чата, пока 3.5 возможно нужно доработать до 4 версии
		ChatRequest request = ChatRequest.builder().model("gpt-3.5-turbo").messages(chatMessages).build();
		return openAI.createChatCompletion(request).get(0).getMessage().getContent(); //создание завершающего чата
    }


	// метод отвечающий за отправку сообщений
	public void sendTextMessage(Long chatId, String text) {
		SendMessage message = new SendMessage();
		message.setText(text);
		message.setChatId(chatId);
		try {
			execute(message);
		} catch (TelegramApiException e) {
			e.printStackTrace();
		}
	}
	// метод для обработки ошибок. в отдельный класс?
	public void handleError(Long chatId, OpenAIError e) {
		sendTextMessage(chatId,"Произошла ошибка при взаимодействии с ChatGPT. Пожалуйста, попробуйте еще раз позже.");
		e.printStackTrace();
	}
}
