package com.aziz0519.aiagent.dto;

import java.util.Map;

import com.aziz0519.aiagent.model.Platform;

public record RunCycleResponse(
    Map<Platform, Integer> scrapeResults,
    int analyzedPosts,
    Long analysisId
) {}