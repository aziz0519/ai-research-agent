package com.aziz0519.aiagent.exception;

public class BadRequestException extends RuntimeException {
    public BadRequestException(String message, Object... args) {
        super(args == null || args.length == 0 ? message : String.format(message, args));
    }
}
