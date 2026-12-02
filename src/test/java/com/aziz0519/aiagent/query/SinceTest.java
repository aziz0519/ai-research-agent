package com.aziz0519.aiagent.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class SinceTest {

    private static final Clock CLOCK = Clock.fixed(
        LocalDateTime.of(2026, 12, 2, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
        ZoneId.systemDefault());

    @Test
    void computesCutoffs() {
        assertThat(Since.ALL.cutoff(CLOCK)).isNull();
        assertThat(Since.LAST_24_HOURS.cutoff(CLOCK)).isEqualTo(LocalDateTime.of(2026, 12, 1, 12, 0));
        assertThat(Since.LAST_7_DAYS.cutoff(CLOCK)).isEqualTo(LocalDateTime.of(2026, 11, 25, 12, 0));
    }
}
