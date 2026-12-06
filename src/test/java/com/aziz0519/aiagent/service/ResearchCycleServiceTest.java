package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.aziz0519.aiagent.dto.RunCycleResponse;
import com.aziz0519.aiagent.exception.BadRequestException;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;

class ResearchCycleServiceTest {

    private final ScrapingOrchestrator orchestrator = mock(ScrapingOrchestrator.class);
    private final ScrapedPostRepository postRepository = mock(ScrapedPostRepository.class);
    private final LlmAnalysisService analysisService = mock(LlmAnalysisService.class);
    private final ResearchCycleService service =
        new ResearchCycleService(this.orchestrator, this.postRepository, this.analysisService);

    @Test
    void analyzesThePostsScrapedDuringThisCycle() {
        final ScrapedPost post = post(1L, "abc");
        when(this.orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 1));
        when(this.postRepository.findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(any()))
            .thenReturn(List.of(post));
        when(this.analysisService.analyze(List.of(post)))
            .thenReturn(TrendAnalysis.builder().id(12L).build());

        final RunCycleResponse response = this.service.runCycle();

        assertThat(response.scrapeResults()).containsEntry(Platform.REDDIT, 1);
        assertThat(response.analyzedPosts()).isEqualTo(1);
        assertThat(response.analysisId()).isEqualTo(12L);
    }

    @Test
    void capturesTheCutoffBeforeScraping() {
        final AtomicReference<LocalDateTime> scrapeTime = new AtomicReference<>();
        when(this.orchestrator.scrapeAll()).thenAnswer(invocation -> {
            scrapeTime.set(LocalDateTime.now());
            return Map.of(Platform.REDDIT, 0);
        });
        when(this.postRepository.findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(any()))
            .thenReturn(List.of());

        this.service.runCycle();

        final ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(this.postRepository)
            .findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(cutoff.capture());
        assertThat(cutoff.getValue()).isBeforeOrEqualTo(scrapeTime.get());
    }

    @Test
    void doesNotCallTheLlmWhenNoNewPostsWereScraped() {
        when(this.orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 0));
        when(this.postRepository.findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(any()))
            .thenReturn(List.of());

        final RunCycleResponse response = this.service.runCycle();

        assertThat(response.analyzedPosts()).isZero();
        assertThat(response.analysisId()).isNull();
        verify(this.analysisService, never()).analyze(any());
    }

    @Test
    void rejectsACycleWhileAnotherIsRunning() throws Exception {
        final CountDownLatch scrapeStarted = new CountDownLatch(1);
        final CountDownLatch releaseScrape = new CountDownLatch(1);
        when(this.orchestrator.scrapeAll()).thenAnswer(invocation -> {
            scrapeStarted.countDown();
            releaseScrape.await(5, TimeUnit.SECONDS);
            return Map.of(Platform.REDDIT, 0);
        });
        when(this.postRepository.findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(any()))
            .thenReturn(List.of());

        final Thread firstCycle = new Thread(this.service::runCycle);
        firstCycle.start();
        try {
            assertThat(scrapeStarted.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(this.service::runCycle)
                .isInstanceOf(BadRequestException.class)
                .hasMessage("A research cycle is already running");
        } finally {
            releaseScrape.countDown();
            firstCycle.join(5000);
        }
    }

    private ScrapedPost post(final Long id, final String externalId) {
        return ScrapedPost.builder()
            .id(id).externalId(externalId).platform(Platform.REDDIT).title("title")
            .build();
    }
}
