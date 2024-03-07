package org.example;

import org.example.bot.Bot_GPT;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

public class Main {
	public static void main(String[] args) throws TelegramApiException {
		TelegramBotsApi bot = new TelegramBotsApi(DefaultBotSession.class);
		bot.registerBot(new Bot_GPT());
		System.out.println("Бот_GPT успешно запущен");
	}
}