package com.aziz0519.aiagent.exception;

public class BadRequestException extends RuntimeException {
    public BadRequestException(String message, Object... args) {
        super(String.format(message, args));
    }
}
