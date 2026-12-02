package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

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
    void statsIncludeEveryPlatformAndOnlyKnownScrapeTimes() {
        when(scrapedPostRepository.count()).thenReturn(10L);
        when(scrapedPostRepository.countByPlatform(Platform.REDDIT)).thenReturn(6L);
        when(scrapedPostRepository.countByPlatform(Platform.HACKERNEWS)).thenReturn(4L);
        when(scrapedPostRepository.countByPlatform(Platform.PRODUCTHUNT)).thenReturn(0L);
        when(scrapedPostRepository.findLastScrapedAtByPlatform()).thenReturn(List.of(
                new PlatformLastScrapedRow(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 11, 0))));
        when(trendTopicRepository.count()).thenReturn(7L);
        when(trendTopicRepository.countByDetectedAtAfter(LocalDateTime.of(2026, 12, 1, 12, 0)))
                .thenReturn(3L);
        when(trendAnalysisRepository.findTopByOrderByAnalyzedAtDesc()).thenReturn(Optional.empty());

        StatsResponse stats = service.getStats();

        assertThat(stats.totalPosts()).isEqualTo(10L);
        assertThat(stats.postsByPlatform())
                .containsEntry(Platform.REDDIT, 6L)
                .containsEntry(Platform.HACKERNEWS, 4L)
                .containsEntry(Platform.PRODUCTHUNT, 0L);
        assertThat(stats.activeTrends()).isEqualTo(3L);
        assertThat(stats.totalTrends()).isEqualTo(7L);
        assertThat(stats.lastAnalysisAt()).isNull();
        assertThat(stats.lastScrapedAtByPlatform())
                .containsOnlyKeys(Platform.REDDIT)
                .containsEntry(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 11, 0));
    }

    @Test
    void statsUseTheRealLastAnalysisTime() {
        when(scrapedPostRepository.count()).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.REDDIT)).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.HACKERNEWS)).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.PRODUCTHUNT)).thenReturn(0L);
        when(scrapedPostRepository.findLastScrapedAtByPlatform()).thenReturn(List.of());
        when(trendTopicRepository.count()).thenReturn(0L);
        when(trendTopicRepository.countByDetectedAtAfter(LocalDateTime.of(2026, 12, 1, 12, 0)))
                .thenReturn(0L);
        when(trendAnalysisRepository.findTopByOrderByAnalyzedAtDesc())
                .thenReturn(Optional.of(com.aziz0519.aiagent.model.TrendAnalysis.builder()
                        .id(7L)
                        .analyzedAt(LocalDateTime.of(2026, 12, 2, 8, 0))
                        .build()));

        StatsResponse stats = service.getStats();

        assertThat(stats.lastAnalysisAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 8, 0));
    }

    private record PlatformLastScrapedRow(Platform platform, LocalDateTime lastScrapedAt)
            implements ScrapedPostRepository.PlatformLastScraped {

        @Override
        public Platform getPlatform() {
            return platform;
        }

        @Override
        public LocalDateTime getLastScrapedAt() {
            return lastScrapedAt;
        }
    }
}