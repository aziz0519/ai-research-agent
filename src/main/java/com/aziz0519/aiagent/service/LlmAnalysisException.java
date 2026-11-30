package com.aziz0519.aiagent.service;

public class LlmAnalysisException extends RuntimeException {

    public LlmAnalysisException(final String message) {
        super(message);
    }

    public LlmAnalysisException(final String message, final Throwable cause) {
        super(message, cause);
    }

}
