package com.aziz0519.aiagent.controller;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.QueryParams;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.TrendService;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trends")
public class TrendController {

    private final TrendService trendService;

    public TrendController(TrendService trendService) {
        this.trendService = trendService;
    }

    @GetMapping
    public PageResponse<TrendSummary> listTrends(
        @RequestParam(name = "page", defaultValue = "0") String page,
        @RequestParam(name = "size", defaultValue = "20") String size,
        @RequestParam(name = "platform", required = false) String platform,
        @RequestParam(name = "category", required = false) String category,
        @RequestParam(name = "since", required = false) String since,
        @RequestParam(name = "sort", required = false, defaultValue = "trendScore") String sort,
        @RequestParam(name = "direction", required = false, defaultValue = "desc") String direction
    ) {
        Platform platformParam = QueryParams.platform(platform);
        String categoryParam = QueryParams.category(category);
        Since sinceParam = QueryParams.since(since);
        int pageParam = QueryParams.page(page);
        int sizeParam = QueryParams.size(size);
        Pageable pageable = QueryParams.trendPageable(pageParam, sizeParam, sort, direction);
        return trendService.searchTrends(platformParam, categoryParam, sinceParam, pageable);
    }

    @GetMapping("/{id}")
    public TrendDetail getTrendDetail(@PathVariable long id) {
        return trendService.getTrendDetail(id);
    }
}