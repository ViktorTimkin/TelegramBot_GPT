package org.example.bot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.objects.Update;

public class Bot_GPT extends TelegramLongPollingBot {

	@Override
	public String getBotToken() {
		return null;
	}
	@Override
	public String getBotUsername() {
		return null;
	}
	@Override
	public void onUpdateReceived(Update update) {

	}
}
