package com.aziz0519.aiagent.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.stereotype.Service;

import com.aziz0519.aiagent.dto.RunCycleResponse;
import com.aziz0519.aiagent.exception.BadRequestException;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResearchCycleService {

    private final ScrapingOrchestrator scrapingOrchestrator;
    private final ScrapedPostRepository postRepository;
    private final LlmAnalysisService analysisService;

    private final ReentrantLock cycleLock = new ReentrantLock();

    public RunCycleResponse runCycle() {
        if (!this.cycleLock.tryLock()) {
            throw new BadRequestException("A research cycle is already running");
        }
        try {
            log.info("===== Research cycle started =====");
            final LocalDateTime cycleStart = LocalDateTime.now();

            final Map<Platform, Integer> scrapeResults = this.scrapingOrchestrator.scrapeAll();
            log.info("Scraping results: {}", scrapeResults);

            final List<ScrapedPost> newPosts = this.postRepository
                .findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(cycleStart);

            TrendAnalysis analysis = null;
            if (!newPosts.isEmpty()) {
                analysis = this.analysisService.analyze(newPosts);
                log.info("LLM analysis completed for {} posts.", newPosts.size());
            }
            log.info("===== Research cycle completed =====");

            return new RunCycleResponse(
                scrapeResults,
                newPosts.size(),
                analysis == null ? null : analysis.getId());
        } finally {
            this.cycleLock.unlock();
        }
    }
}
