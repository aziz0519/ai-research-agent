package com.aziz0519.aiagent.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.RunCycleResponse;
import com.aziz0519.aiagent.exception.BadRequestException;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.service.ResearchCycleService;
import com.aziz0519.aiagent.service.ScrapingOrchestrator;

@WebMvcTest(ScrapeController.class)
class ScrapeControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean ScrapingOrchestrator orchestrator;
    @MockitoBean ResearchCycleService cycleService;

    @Test
    void runReturnsNullAnalysisIdWhenNothingWasAnalyzed() throws Exception {
        when(cycleService.runCycle())
            .thenReturn(new RunCycleResponse(Map.of(Platform.REDDIT, 3), 0, null));

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scrapeResults.REDDIT").value(3))
            .andExpect(jsonPath("$.analyzedPosts").value(0))
            .andExpect(jsonPath("$.analysisId").value(nullValue()));
    }

    @Test
    void runReturnsTheAnalysisId() throws Exception {
        when(cycleService.runCycle())
            .thenReturn(new RunCycleResponse(Map.of(Platform.REDDIT, 1), 1, 12L));

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.analyzedPosts").value(1))
            .andExpect(jsonPath("$.analysisId").value(12));
    }

    @Test
    void runReturnsBadRequestWhenACycleIsAlreadyRunning() throws Exception {
        when(cycleService.runCycle())
            .thenThrow(new BadRequestException("A research cycle is already running"));

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("A research cycle is already running"));
    }

    @Test
    void platformScrapeReturnsPostSummaries() throws Exception {
        when(orchestrator.scrapePlatform(Platform.REDDIT))
            .thenReturn(List.of(scrapedPost(55L, "1abc23", Platform.REDDIT)));

        mockMvc.perform(post("/api/scrape/platform/REDDIT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(55))
            .andExpect(jsonPath("$[0].externalId").value("1abc23"))
            .andExpect(jsonPath("$[0].platform").value("REDDIT"));
    }

    @Test
    void invalidPlatformPathReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(post("/api/scrape/platform/TWITTER"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'TWITTER' for parameter 'platform'"));
    }

    private ScrapedPost scrapedPost(Long id, String externalId, Platform platform) {
        return ScrapedPost.builder()
            .id(id).externalId(externalId).platform(platform)
            .title("title").content("content").score(10).commentCount(2)
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 0))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();
    }
}
