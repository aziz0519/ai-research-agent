package com.aziz0519.aiagent.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.dto.RunCycleResponse;
import com.aziz0519.aiagent.mapper.PostMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.service.LlmAnalysisService;
import com.aziz0519.aiagent.service.ScrapingOrchestrator;

import lombok.RequiredArgsConstructor;




@RestController
@RequestMapping("/api/scrape")
@RequiredArgsConstructor
public class ScrapeController {

    private final ScrapingOrchestrator orchestrator;
    private final LlmAnalysisService analysisService;
    private final ScrapedPostRepository postRepository;

    @PostMapping("/run")
    public RunCycleResponse triggerFullCycle() {
        final Map<Platform, Integer> scrapeResults = this.orchestrator.scrapeAll();
        final LocalDateTime since = LocalDateTime.now().minusHours(6);
        final List<ScrapedPost> posts = this.postRepository.findAllByScrapedAtAfterOrderByScoreDesc(since);
        TrendAnalysis analysis = null;
        if (!posts.isEmpty()) {
            analysis = this.analysisService.analyze(posts);
        }
        return new RunCycleResponse(
            scrapeResults,
            posts.size(),
            analysis == null ? null : analysis.getId()
        );
    }

    @PostMapping("/platform/{platform}")
    public List<PostSummary> scrapePlatform(
        @PathVariable
        final Platform platform
    ) {
        return this.orchestrator.scrapePlatform(platform).stream()
            .map(PostMapper::toSummary)
            .toList();
    }



}
