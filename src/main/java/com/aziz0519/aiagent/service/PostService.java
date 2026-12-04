package com.aziz0519.aiagent.service;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.mapper.PostMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class PostService {

    private final ScrapedPostRepository postRepository;
    private final Clock clock;

    public PostService(ScrapedPostRepository postRepository, Clock clock) {
        this.postRepository = postRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<PostSummary> listPosts(Platform platform, Since since, Pageable pageable) {
        LocalDateTime scrapedAfter = since.cutoff(clock);
        Page<ScrapedPost> page = postRepository.search(platform, scrapedAfter, pageable);
        return PageResponse.from(page.map(PostMapper::toSummary));
    }
}
