package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    private static final Clock CLOCK = Clock.fixed(
        LocalDateTime.of(2026, 12, 2, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
        ZoneId.systemDefault());

    @Mock ScrapedPostRepository postRepository;

    PostService service;

    @BeforeEach
    void setUp() {
        service = new PostService(postRepository, CLOCK);
    }

    @Test
    void mapsPagedPostsAndUsesTheSinceCutoff() {
        ScrapedPost post = ScrapedPost.builder()
            .id(55L).externalId("1abc23").platform(Platform.REDDIT)
            .title("title").content("a".repeat(281))
            .score(312).commentCount(47).subReddit("programming")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();
        when(postRepository.search(
                eq(Platform.REDDIT), eq(LocalDateTime.of(2026, 12, 1, 12, 0)), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(post), PageRequest.of(0, 20), 1));

        PageResponse<PostSummary> result = service.listPosts(
            Platform.REDDIT, Since.LAST_24_HOURS, PageRequest.of(0, 20));

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).contentPreview()).hasSize(280);
        assertThat(result.totalElements()).isEqualTo(1);
    }
}
