package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.mapper.TrendMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.repository.TrendTopicRepository;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;

@ExtendWith(MockitoExtension.class)
class TrendServiceTest {

    private static final Clock CLOCK = Clock.fixed(
        LocalDateTime.of(2026, 12, 2, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
        ZoneId.systemDefault());

    @Mock TrendTopicRepository trendTopicRepository;
    @Mock ScrapedPostRepository scrapedPostRepository;
    @Mock TrendAnalysisRepository trendAnalysisRepository;

    TrendService service;

    @BeforeEach
    void setUp() {
        service = new TrendService(trendTopicRepository, scrapedPostRepository, trendAnalysisRepository, CLOCK);
    }

    @Test
    void searchMapsPagedTrendsAndUsesTheSinceCutoff() {
        TrendTopic topic = TrendTopic.builder()
            .id(12L).topic("AI code review").summary("summary").category("DevTools")
            .mentionCount(14).trendScore(0.92).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.of(2026, 12, 2, 6, 0)).build();
        Page<TrendTopic> page = new PageImpl<>(List.of(topic), PageRequest.of(0, 10), 1);
        when(trendTopicRepository.search(
            eq(Platform.REDDIT), eq("DevTools"), eq(LocalDateTime.of(2026, 12, 1, 12, 0)), any(Pageable.class)))
            .thenReturn(page);

        PageResponse<TrendSummary> result = service.searchTrends(
            Platform.REDDIT, "DevTools", Since.LAST_24_HOURS, PageRequest.of(0, 10));

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).signalPercent()).isEqualTo(92);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.totalPages()).isEqualTo(1);
    }
}