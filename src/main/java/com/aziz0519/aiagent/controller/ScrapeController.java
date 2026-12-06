package com.aziz0519.aiagent.controller;

import java.util.List;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.dto.RunCycleResponse;
import com.aziz0519.aiagent.mapper.PostMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.service.ResearchCycleService;
import com.aziz0519.aiagent.service.ScrapingOrchestrator;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/scrape")
@RequiredArgsConstructor
public class ScrapeController {

    private final ScrapingOrchestrator orchestrator;
    private final ResearchCycleService cycleService;

    @PostMapping("/run")
    public RunCycleResponse triggerFullCycle() {
        return this.cycleService.runCycle();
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
