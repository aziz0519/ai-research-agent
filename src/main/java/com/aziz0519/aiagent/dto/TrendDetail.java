package com.aziz0519.aiagent.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.aziz0519.aiagent.model.Platform;

public record TrendDetail(
    Long id,
    String topic,
    String summary,
    String category,
    int mentionCount,
    double trendScore,
    int signalPercent,
    Platform primaryPlatform,
    LocalDateTime detectedAt,
    String reasoning,
    Long analysisId,
    List<RelatedPost> relatedPosts,
    List<String> unresolvedRelatedIds
) {}