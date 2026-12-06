package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.scraper.PlatformScraper;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class ScrapingOrchestratorTest {

    private final ScrapedPostRepository postRepository = mock(ScrapedPostRepository.class);
    private final Logger logger = (Logger) LoggerFactory.getLogger(ScrapingOrchestrator.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        this.appender.start();
        this.logger.addAppender(this.appender);
    }

    @AfterEach
    void detachAppender() {
        this.logger.detachAppender(this.appender);
    }

    @Test
    void aFailingScraperDoesNotStopTheOthersAndLogsTheCause() {
        final PlatformScraper failing = mock(PlatformScraper.class);
        when(failing.getPlatform()).thenReturn(Platform.REDDIT);
        when(failing.scrape()).thenThrow(new RuntimeException("blocked"));

        final ScrapedPost post = ScrapedPost.builder()
            .externalId("abc").platform(Platform.HACKERNEWS).title("title").build();
        final PlatformScraper working = mock(PlatformScraper.class);
        when(working.getPlatform()).thenReturn(Platform.HACKERNEWS);
        when(working.scrape()).thenReturn(List.of(post));
        when(this.postRepository.saveAll(List.of(post))).thenReturn(List.of(post));

        final ScrapingOrchestrator orchestrator =
            new ScrapingOrchestrator(List.of(failing, working), this.postRepository);

        final Map<Platform, Integer> results = orchestrator.scrapeAll();

        assertThat(results)
            .containsEntry(Platform.REDDIT, 0)
            .containsEntry(Platform.HACKERNEWS, 1);
        verify(this.postRepository).saveAll(List.of(post));

        final ILoggingEvent errorLog = this.appender.list.stream()
            .filter(event -> event.getLevel() == Level.ERROR)
            .findFirst()
            .orElseThrow();
        assertThat(errorLog.getThrowableProxy()).isNotNull();
        assertThat(errorLog.getThrowableProxy().getClassName()).isEqualTo(RuntimeException.class.getName());
    }
}
