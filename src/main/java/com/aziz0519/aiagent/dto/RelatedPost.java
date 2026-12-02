package com.aziz0519.aiagent.dto;

import java.time.LocalDateTime;

import com.aziz0519.aiagent.model.Platform;

public record RelatedPost(
    Long id,
    String externalId,
    Platform platform,
    String title,
    String url,
    String author,
    int score,
    int commentCount,
    String subReddit,
    LocalDateTime postedAt,
    LocalDateTime scrapedAt
) {}