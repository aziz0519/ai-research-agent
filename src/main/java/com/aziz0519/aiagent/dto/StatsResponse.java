package com.aziz0519.aiagent.dto;

import java.time.LocalDateTime;
import java.util.Map;

import com.aziz0519.aiagent.model.Platform;

public record StatsResponse(
    long totalPosts,
    Map<Platform, Long> postsByPlatform,
    long activeTrends,
    long totalTrends,
    LocalDateTime lastAnalysisAt,
    Map<Platform, LocalDateTime> lastScrapedAtByPlatform
) {}