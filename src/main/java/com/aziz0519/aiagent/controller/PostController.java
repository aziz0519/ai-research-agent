package com.aziz0519.aiagent.controller;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.QueryParams;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.PostService;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public PageResponse<PostSummary> listPosts(
        @RequestParam(name = "page", defaultValue = "0") String page,
        @RequestParam(name = "size", defaultValue = "20") String size,
        @RequestParam(name = "platform", required = false) String platform,
        @RequestParam(name = "since", required = false) String since,
        @RequestParam(name = "sort", required = false, defaultValue = "scrapedAt") String sort,
        @RequestParam(name = "direction", required = false, defaultValue = "desc") String direction
    ) {
        Platform platformParam = QueryParams.platform(platform);
        Since sinceParam = QueryParams.since(since);
        int pageParam = QueryParams.page(page);
        int sizeParam = QueryParams.size(size);
        Pageable pageable = QueryParams.postPageable(pageParam, sizeParam, sort, direction);
        return postService.listPosts(platformParam, sinceParam, pageable);
    }
}
