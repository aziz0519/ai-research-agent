package com.aziz0519.aiagent.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.service.TrendService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final TrendService trendService;

    @GetMapping
    public StatsResponse getStats() {
        return this.trendService.getStats();
    }
}
