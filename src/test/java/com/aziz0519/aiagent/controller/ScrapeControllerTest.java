package com.aziz0519.aiagent.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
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

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.service.LlmAnalysisService;
import com.aziz0519.aiagent.service.ScrapingOrchestrator;

@WebMvcTest(ScrapeController.class)
class ScrapeControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean ScrapingOrchestrator orchestrator;
    @MockitoBean LlmAnalysisService analysisService;
    @MockitoBean ScrapedPostRepository postRepository;

    @Test
    void runReturnsNullAnalysisIdWhenNothingWasAnalyzed() throws Exception {
        when(orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 3));
        when(postRepository.findAllByScrapedAtAfterOrderByScoreDesc(any())).thenReturn(List.of());

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scrapeResults.REDDIT").value(3))
            .andExpect(jsonPath("$.analyzedPosts").value(0))
            .andExpect(jsonPath("$.analysisId").value(nullValue()));
    }

    @Test
    void runReturnsTheAnalysisId() throws Exception {
        ScrapedPost post = scrapedPost(1L, "abc", Platform.REDDIT);
        when(orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 1));
        when(postRepository.findAllByScrapedAtAfterOrderByScoreDesc(any())).thenReturn(List.of(post));
        when(analysisService.analyze(List.of(post)))
            .thenReturn(TrendAnalysis.builder().id(12L).rawAnalysis("raw").build());

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.analyzedPosts").value(1))
            .andExpect(jsonPath("$.analysisId").value(12));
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
