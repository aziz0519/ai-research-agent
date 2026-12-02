package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.RelatedPost;
import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.exception.ResourceNotFoundException;
import com.aziz0519.aiagent.mapper.TrendMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.repository.TrendTopicRepository;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;

@ExtendWith(MockitoExtension.class)
class TrendServiceTest {

    private static final Clock CLOCK = Clock.fixed(
        LocalDateTime.of(2026, 12, 2, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
        ZoneId.systemDefault());

    @Mock TrendTopicRepository trendTopicRepository;
    @Mock ScrapedPostRepository scrapedPostRepository;
    @Mock TrendAnalysisRepository trendAnalysisRepository;

    TrendService service;

    @BeforeEach
    void setUp() {
        service = new TrendService(trendTopicRepository, scrapedPostRepository, trendAnalysisRepository, CLOCK);
    }

    @Test
    void searchMapsPagedTrendsAndUsesTheSinceCutoff() {
        TrendTopic topic = TrendTopic.builder()
            .id(12L).topic("AI code review").summary("summary").category("DevTools")
            .mentionCount(14).trendScore(0.92).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.of(2026, 12, 2, 6, 0)).build();
        Page<TrendTopic> page = new PageImpl<>(List.of(topic), PageRequest.of(0, 10), 1);
        when(trendTopicRepository.search(
            eq(Platform.REDDIT), eq("DevTools"), eq(LocalDateTime.of(2026, 12, 1, 12, 0)), any(Pageable.class)))
            .thenReturn(page);

        PageResponse<TrendSummary> result = service.searchTrends(
            Platform.REDDIT, "DevTools", Since.LAST_24_HOURS, PageRequest.of(0, 10));

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).signalPercent()).isEqualTo(92);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.totalPages()).isEqualTo(1);
    }

    @Test
    void getTrendDetailReturnsDetailWithRelatedPosts() {
        TrendAnalysis analysis = TrendAnalysis.builder().id(7L).build();

        TrendTopic topic = TrendTopic.builder()
            .id(42L)
            .topic("AI agents")
            .summary("Summary of AI agents trend")
            .category("AI")
            .mentionCount(25)
            .trendScore(0.87)
            .primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.of(2026, 12, 1, 10, 0))
            .reasoning("Mention volume doubled across three subreddits in 24 hours.")
            .samplePostIds("post1,post2,post3")
            .analysis(analysis)
            .build();

        when(trendTopicRepository.findById(42L)).thenReturn(Optional.of(topic));

        ScrapedPost post1 = ScrapedPost.builder()
            .id(55L).externalId("post1").platform(Platform.REDDIT)
            .title("We replaced manual code review with an agent")
            .url("https://reddit.com/r/programming/comments/post1")
            .author("someone").score(312).commentCount(47).subReddit("programming")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();

        ScrapedPost post2 = ScrapedPost.builder()
            .id(56L).externalId("post2").platform(Platform.REDDIT)
            .title("AI agents in production")
            .url("https://reddit.com/r/MachineLearning/comments/post2")
            .author("researcher").score(189).commentCount(23).subReddit("MachineLearning")
            .postedAt(LocalDateTime.of(2026, 12, 1, 20, 5))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 2, 30))
            .build();

        when(scrapedPostRepository.findByExternalIdIn(List.of("post1", "post2", "post3")))
            .thenReturn(List.of(post1, post2));

        TrendDetail detail = service.getTrendDetail(42L);

        assertThat(detail.id()).isEqualTo(42L);
        assertThat(detail.topic()).isEqualTo("AI agents");
        assertThat(detail.reasoning()).isEqualTo("Mention volume doubled across three subreddits in 24 hours.");
        assertThat(detail.analysisId()).isEqualTo(7L);
        assertThat(detail.relatedPosts()).hasSize(2);
        assertThat(detail.relatedPosts().get(0).externalId()).isEqualTo("post1");
        assertThat(detail.relatedPosts().get(1).externalId()).isEqualTo("post2");
        assertThat(detail.unresolvedRelatedIds()).containsExactly("post3");
    }

    @Test
    void getTrendDetailWithNoSamplePostIdsReturnsEmptyRelatedPosts() {
        TrendTopic topic = TrendTopic.builder()
            .id(1L).topic("Empty trend").summary("").category("Test")
            .mentionCount(5).trendScore(0.5).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.now(CLOCK)).samplePostIds("")
            .build();

        when(trendTopicRepository.findById(1L)).thenReturn(Optional.of(topic));

        TrendDetail detail = service.getTrendDetail(1L);

        assertThat(detail.relatedPosts()).isEmpty();
        assertThat(detail.unresolvedRelatedIds()).isEmpty();
    }

    @Test
    void getTrendDetailWithNullSamplePostIdsReturnsEmptyRelatedPosts() {
        TrendTopic topic = TrendTopic.builder()
            .id(2L).topic("Null trend").summary("").category("Test")
            .mentionCount(5).trendScore(0.5).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.now(CLOCK)).samplePostIds(null)
            .build();

        when(trendTopicRepository.findById(2L)).thenReturn(Optional.of(topic));

        TrendDetail detail = service.getTrendDetail(2L);

        assertThat(detail.relatedPosts()).isEmpty();
        assertThat(detail.unresolvedRelatedIds()).isEmpty();
    }

    @Test
    void getTrendDetailThrowsWhenTrendNotFound() {
        when(trendTopicRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTrendDetail(999L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Trend not found with id: 999");
    }

    @Test
    void getTrendDetailResolvesBestMatchByPrimaryPlatform() {
        TrendTopic topic = TrendTopic.builder()
            .id(10L).topic("Cross-platform trend").summary("").category("Test")
            .mentionCount(10).trendScore(0.6).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.now(CLOCK)).samplePostIds("shared-id")
            .build();

        when(trendTopicRepository.findById(10L)).thenReturn(Optional.of(topic));

        ScrapedPost redditPost = ScrapedPost.builder()
            .id(100L).externalId("shared-id").platform(Platform.REDDIT)
            .title("Reddit post").url("https://reddit.com/r/test/comments/shared-id")
            .author("redditor").score(100).commentCount(10).subReddit("test")
            .postedAt(LocalDateTime.now(CLOCK).minusDays(1))
            .scrapedAt(LocalDateTime.now(CLOCK).minusHours(2))
            .build();

        ScrapedPost hnPost = ScrapedPost.builder()
            .id(101L).externalId("shared-id").platform(Platform.HACKERNEWS)
            .title("HN post").url("https://news.ycombinator.com/item?id=shared-id")
            .author("hacker").score(200).commentCount(50).subReddit(null)
            .postedAt(LocalDateTime.now(CLOCK).minusDays(1))
            .scrapedAt(LocalDateTime.now(CLOCK).minusHours(1))
            .build();

        when(scrapedPostRepository.findByExternalIdIn(List.of("shared-id")))
            .thenReturn(List.of(redditPost, hnPost));

        TrendDetail detail = service.getTrendDetail(10L);

        assertThat(detail.relatedPosts()).hasSize(1);
        assertThat(detail.relatedPosts().get(0).platform()).isEqualTo(Platform.REDDIT);
        assertThat(detail.unresolvedRelatedIds()).isEmpty();
    }

    @Test
    void getTrendDetailResolvesMostRecentWhenNoPrimaryPlatformMatch() {
        TrendTopic topic = TrendTopic.builder()
            .id(11L).topic("No primary platform trend").summary("").category("Test")
            .mentionCount(10).trendScore(0.6).primaryPlatform(null)
            .detectedAt(LocalDateTime.now(CLOCK)).samplePostIds("shared-id")
            .build();

        when(trendTopicRepository.findById(11L)).thenReturn(Optional.of(topic));

        ScrapedPost olderPost = ScrapedPost.builder()
            .id(200L).externalId("shared-id").platform(Platform.REDDIT)
            .title("Older post").url("https://reddit.com/r/test/comments/shared-id")
            .author("user1").score(50).commentCount(5).subReddit("test")
            .postedAt(LocalDateTime.now(CLOCK).minusDays(2))
            .scrapedAt(LocalDateTime.now(CLOCK).minusHours(3))
            .build();

        ScrapedPost newerPost = ScrapedPost.builder()
            .id(201L).externalId("shared-id").platform(Platform.HACKERNEWS)
            .title("Newer post").url("https://news.ycombinator.com/item?id=shared-id")
            .author("user2").score(75).commentCount(10).subReddit(null)
            .postedAt(LocalDateTime.now(CLOCK).minusDays(1))
            .scrapedAt(LocalDateTime.now(CLOCK).minusHours(1))
            .build();

        when(scrapedPostRepository.findByExternalIdIn(List.of("shared-id")))
            .thenReturn(List.of(olderPost, newerPost));

        TrendDetail detail = service.getTrendDetail(11L);

        assertThat(detail.relatedPosts()).hasSize(1);
        assertThat(detail.relatedPosts().get(0).platform()).isEqualTo(Platform.HACKERNEWS);
        assertThat(detail.relatedPosts().get(0).scrapedAt()).isEqualTo(newerPost.getScrapedAt());
        assertThat(detail.unresolvedRelatedIds()).isEmpty();
    }

    @Test
    void getTrendDetailDeduplicatesSamplePostIdsInStoredOrder() {
        TrendTopic topic = TrendTopic.builder()
            .id(12L).topic("Duplicate IDs trend").summary("").category("Test")
            .mentionCount(10).trendScore(0.6).primaryPlatform(Platform.REDDIT)
            .detectedAt(LocalDateTime.now(CLOCK)).samplePostIds("postA,postB,postA,postC")
            .build();

        when(trendTopicRepository.findById(12L)).thenReturn(Optional.of(topic));

        ScrapedPost postA = ScrapedPost.builder()
            .id(300L).externalId("postA").platform(Platform.REDDIT)
            .title("Post A").url("https://reddit.com/r/test/comments/postA")
            .author("authorA").score(10).commentCount(1).subReddit("test")
            .postedAt(LocalDateTime.now(CLOCK)).scrapedAt(LocalDateTime.now(CLOCK))
            .build();

        ScrapedPost postB = ScrapedPost.builder()
            .id(301L).externalId("postB").platform(Platform.REDDIT)
            .title("Post B").url("https://reddit.com/r/test/comments/postB")
            .author("authorB").score(20).commentCount(2).subReddit("test")
            .postedAt(LocalDateTime.now(CLOCK)).scrapedAt(LocalDateTime.now(CLOCK))
            .build();

        when(scrapedPostRepository.findByExternalIdIn(List.of("postA", "postB", "postC")))
            .thenReturn(List.of(postA, postB));

        TrendDetail detail = service.getTrendDetail(12L);

        assertThat(detail.relatedPosts()).hasSize(2);
        assertThat(detail.relatedPosts().get(0).externalId()).isEqualTo("postA");
        assertThat(detail.relatedPosts().get(1).externalId()).isEqualTo("postB");
        assertThat(detail.unresolvedRelatedIds()).containsExactly("postC");
    }
}