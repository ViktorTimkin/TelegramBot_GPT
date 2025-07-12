package org.example.bot.web;

/**
 * SearchResult — результат одного пункта из Google Search
 */
public record SearchResult(String title, String link, String snippet, String content) {}
