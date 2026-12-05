package com.aziz0519.aiagent.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@Transactional
class TrendApiIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired MockMvc mockMvc;
    @Autowired ScrapedPostRepository postRepository;
    @Autowired TrendTopicRepository topicRepository;
    @Autowired TrendAnalysisRepository analysisRepository;
    @Autowired EntityManager entityManager;

    @Test
    void servesStatsPagedTrendsAndResolvedDetail() throws Exception {
        ScrapedPost reddit = postRepository.saveAndFlush(post("1abc23", Platform.REDDIT, 312));
        postRepository.saveAndFlush(post("2def45", Platform.HACKERNEWS, 90));
        TrendAnalysis analysis = analysisRepository.saveAndFlush(TrendAnalysis.builder()
            .rawAnalysis("raw").platform(Platform.REDDIT).postsAnalysis(2).build());
        TrendTopic trend = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("AI code review").summary("summary").reasoning("reasoning")
            .category("DevTools").mentionCount(2).trendScore(0.92)
            .primaryPlatform(Platform.REDDIT).samplePostIds("1abc23")
            .analysis(analysis).build());
        entityManager.clear();

        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalPosts").value(2))
            .andExpect(jsonPath("$.postsByPlatform.REDDIT").value(1))
            .andExpect(jsonPath("$.activeTrends").value(1));

        mockMvc.perform(get("/api/trends").param("platform", "REDDIT").param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(trend.getId()))
            .andExpect(jsonPath("$.content[0].signalPercent").value(92))
            .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/trends/{id}", trend.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reasoning").value("reasoning"))
            .andExpect(jsonPath("$.relatedPosts[0].id").value(reddit.getId()))
            .andExpect(jsonPath("$.relatedPosts[0].externalId").value("1abc23"))
            .andExpect(jsonPath("$.unresolvedRelatedIds").isEmpty());

        mockMvc.perform(get("/api/posts").param("platform", "HACKERNEWS"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].externalId").value("2def45"))
            .andExpect(jsonPath("$.content[0].content").doesNotExist());
    }

    private ScrapedPost post(String externalId, Platform platform, int score) {
        return ScrapedPost.builder()
            .externalId(externalId).platform(platform).title("title-" + externalId)
            .content("content-" + externalId).url("https://example.com/" + externalId)
            .author("author").score(score).commentCount(4).subReddit("java")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 0))
            .build();
    }
}
