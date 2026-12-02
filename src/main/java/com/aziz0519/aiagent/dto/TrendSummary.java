package com.aziz0519.aiagent.dto;

import java.time.LocalDateTime;

import com.aziz0519.aiagent.model.Platform;

public record TrendSummary(
    Long id,
    String topic,
    String summary,
    String category,
    int mentionCount,
    double trendScore,
    int signalPercent,
    Platform primaryPlatform,
    LocalDateTime detectedAt
) {}