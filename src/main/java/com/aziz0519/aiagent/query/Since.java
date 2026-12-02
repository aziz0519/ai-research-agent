package com.aziz0519.aiagent.query;

import com.aziz0519.aiagent.exception.BadRequestException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public enum Since {
    ALL(null),
    LAST_24_HOURS("24h"),
    LAST_7_DAYS("7d");

    private final String value;

    Since(String value) {
        this.value = value;
    }

    public static Since parse(String raw) {
        for (Since since : values()) {
            if (since.value != null && since.value.equalsIgnoreCase(raw)) {
                return since;
            }
        }
        throw new BadRequestException("Invalid value '%s' for parameter 'since'", raw);
    }

    public LocalDateTime cutoff(Clock clock) {
        return switch (this) {
            case ALL -> null;
            case LAST_24_HOURS -> LocalDateTime.now(clock).minus(24, ChronoUnit.HOURS);
            case LAST_7_DAYS -> LocalDateTime.now(clock).minus(7, ChronoUnit.DAYS);
        };
    }
}
