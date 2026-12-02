package com.aziz0519.aiagent.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.service.TrendService;

@WebMvcTest(StatsController.class)
class StatsControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean TrendService trendService;

    @Test
    void returnsStatsWithIsoTimestamps() throws Exception {
        when(trendService.getStats()).thenReturn(new StatsResponse(
                10L,
                Map.of(Platform.REDDIT, 6L, Platform.HACKERNEWS, 4L, Platform.PRODUCTHUNT, 0L),
                3L,
                7L,
                LocalDateTime.of(2026, 12, 2, 8, 0),
                Map.of(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 7, 59, 12))));

        mockMvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPosts").value(10))
                .andExpect(jsonPath("$.postsByPlatform.REDDIT").value(6))
                .andExpect(jsonPath("$.postsByPlatform.PRODUCTHUNT").value(0))
                .andExpect(jsonPath("$.activeTrends").value(3))
                .andExpect(jsonPath("$.totalTrends").value(7))
                .andExpect(jsonPath("$.lastAnalysisAt").value("2026-12-02T08:00:00"))
                .andExpect(jsonPath("$.lastScrapedAtByPlatform.REDDIT").value("2026-12-02T07:59:12"));
    }
}