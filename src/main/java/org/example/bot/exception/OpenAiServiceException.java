package org.example.bot.exception;


/**
 * Исключение верхнего уровня для ошибок при обращении к OpenAI API.
 * Используется для обработки проблем сети, формата ответа и прочего.
 */
public class OpenAiServiceException extends RuntimeException {
    public OpenAiServiceException(String message) {
        super(message);
    }

    public OpenAiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
