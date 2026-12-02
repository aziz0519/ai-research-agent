package com.aziz0519.aiagent.dto;

import java.time.LocalDateTime;

import com.aziz0519.aiagent.model.Platform;

public record PostSummary(
    Long id,
    Platform platform,
    String externalId,
    String title,
    String url,
    String author,
    int score,
    int commentCount,
    String subReddit,
    String contentPreview,
    LocalDateTime postedAt,
    LocalDateTime scrapedAt
) {}