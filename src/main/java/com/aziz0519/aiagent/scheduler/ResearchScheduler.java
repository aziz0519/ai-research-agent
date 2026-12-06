package com.aziz0519.aiagent.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.aziz0519.aiagent.exception.BadRequestException;
import com.aziz0519.aiagent.service.ResearchCycleService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class ResearchScheduler {

    private final ResearchCycleService researchCycleService;

    @Scheduled(cron = "${scraping.cron}")
    public void runResearchCycle() {
        try {
            this.researchCycleService.runCycle();
        } catch (final BadRequestException e) {
            log.warn("Skipped scheduled research cycle: {}", e.getMessage());
        }
    }

}
