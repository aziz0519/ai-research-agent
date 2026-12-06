package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.query.QueryParams;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

@Testcontainers
@SpringBootTest
@ActiveProfiles("postgres-test")
@Transactional
class PostgresRepositoryIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired ScrapedPostRepository postRepository;
    @Autowired TrendTopicRepository topicRepository;
    @Autowired TrendAnalysisRepository analysisRepository;
    @Autowired EntityManager entityManager;

    @Test
    void duplicateExternalIdOnSamePlatformIsRejected() {
        postRepository.saveAndFlush(post("dup", Platform.REDDIT, 1));

        assertThatThrownBy(() -> postRepository.saveAndFlush(post("dup", Platform.REDDIT, 2)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameExternalIdOnDifferentPlatformIsAllowed() {
        postRepository.saveAndFlush(post("shared", Platform.REDDIT, 1));
        postRepository.saveAndFlush(post("shared", Platform.HACKERNEWS, 2));

        assertThat(postRepository.count()).isEqualTo(2);
    }

    @Test
    void derivedQueriesReturnExpectedRows() {
        ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
        ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
        ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));

        setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
        setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
        setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
        entityManager.clear();

        Pageable byScrapedAt = PageRequest.of(0, 10,
            Sort.by(Sort.Direction.DESC, "scrapedAt").and(Sort.by(Sort.Direction.DESC, "id")));

        assertThat(postRepository.search(null, null, byScrapedAt).getContent())
            .extracting(ScrapedPost::getExternalId)
            .containsExactly("c", "b", "a");
        assertThat(postRepository.search(Platform.REDDIT, null, byScrapedAt).getContent())
            .extracting(ScrapedPost::getExternalId)
            .containsExactly("b", "a");
        assertThat(postRepository.search(null, LocalDateTime.of(2026, 1, 1, 12, 0), byScrapedAt).getContent())
            .extracting(ScrapedPost::getExternalId)
            .containsExactly("c", "b");
        assertThat(postRepository.findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(
                LocalDateTime.of(2026, 1, 1, 12, 0)))
            .extracting(ScrapedPost::getExternalId)
            .containsExactly("b", "c");
        assertThat(postRepository.existsByExternalIdAndPlatform("a", Platform.REDDIT)).isTrue();
        assertThat(postRepository.existsByExternalIdAndPlatform("a", Platform.HACKERNEWS)).isFalse();
        assertThat(postRepository.countByPlatform(Platform.REDDIT))
            .isEqualTo(2L);
    }

    @Test
    void postSearchFiltersAndPagesDeterministically() {
        ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
        ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
        ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));
        setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
        setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
        setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
        entityManager.clear();

        Pageable byScrapedAt = PageRequest.of(0, 1,
            Sort.by(Sort.Direction.DESC, "scrapedAt").and(Sort.by(Sort.Direction.DESC, "id")));

        var filtered = postRepository.search(
            Platform.REDDIT, LocalDateTime.of(2026, 1, 1, 12, 0), byScrapedAt);

        assertThat(filtered.getContent()).extracting(ScrapedPost::getExternalId).containsExactly("b");
        assertThat(filtered.getTotalElements()).isEqualTo(1);
        assertThat(filtered.getTotalPages()).isEqualTo(1);

        var first = postRepository.search(Platform.REDDIT, null, byScrapedAt);
        assertThat(first.getContent()).extracting(ScrapedPost::getExternalId).containsExactly("b");
        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(first.getTotalPages()).isEqualTo(2);

        var second = postRepository.search(Platform.REDDIT, null, byScrapedAt.next());
        assertThat(second.getContent()).extracting(ScrapedPost::getExternalId).containsExactly("a");
        assertThat(second.getTotalElements()).isEqualTo(2);
        assertThat(second.getTotalPages()).isEqualTo(2);
    }

    @Test
    void lastScrapedAtGroupsByPlatform() {
        ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
        ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
        ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));
        setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
        setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
        setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
        entityManager.clear();

        assertThat(postRepository.findLastScrapedAtByPlatform())
            .extracting(
                ScrapedPostRepository.PlatformLastScraped::getPlatform,
                ScrapedPostRepository.PlatformLastScraped::getLastScrapedAt)
            .containsExactlyInAnyOrder(
                tuple(Platform.REDDIT, LocalDateTime.of(2026, 1, 2, 0, 0)),
                tuple(Platform.HACKERNEWS, LocalDateTime.of(2026, 1, 3, 0, 0)));
    }

    @Test
    void findByExternalIdInReturnsRowsAcrossPlatforms() {
        postRepository.saveAndFlush(post("shared", Platform.REDDIT, 5));
        postRepository.saveAndFlush(post("shared", Platform.HACKERNEWS, 7));
        postRepository.saveAndFlush(post("other", Platform.REDDIT, 9));
        entityManager.clear();

        assertThat(postRepository.findByExternalIdIn(List.of("shared")))
            .extracting(ScrapedPost::getExternalId, ScrapedPost::getPlatform)
            .containsExactlyInAnyOrder(
                tuple("shared", Platform.REDDIT),
                tuple("shared", Platform.HACKERNEWS));
    }

    @Test
    void trendSearchUsesPageableSortAndIdTieBreaker() {
        TrendTopic first = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("First").primaryPlatform(Platform.REDDIT).category("AI/ML").trendScore(0.9).build());
        TrendTopic second = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("Second").primaryPlatform(Platform.REDDIT).category("AI/ML").trendScore(0.9).build());
        TrendTopic low = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("Low").primaryPlatform(Platform.REDDIT).category("AI/ML").trendScore(0.2).build());

        LocalDateTime cutoff = LocalDateTime.now().minusDays(2);
        entityManager.createQuery("update TrendTopic t set t.detectedAt = :time where t.id = :id")
            .setParameter("time", cutoff.minusDays(1))
            .setParameter("id", second.getId())
            .executeUpdate();
        entityManager.clear();

        assertThat(topicRepository.search(null, null, null,
                QueryParams.trendPageable(0, 2, null, null)).getContent())
            .extracting(TrendTopic::getId)
            .containsExactly(second.getId(), first.getId());
        assertThat(topicRepository.search(Platform.REDDIT, "AI/ML", cutoff,
                QueryParams.trendPageable(0, 2, null, null)).getContent())
            .extracting(TrendTopic::getId)
            .containsExactly(first.getId(), low.getId());
    }

    @Test
    void trendSearchReturnsFilteredRows() {
        TrendTopic a = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("a").primaryPlatform(Platform.REDDIT).category("DevTools").build());
        TrendTopic b = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("b").primaryPlatform(Platform.REDDIT).category("AI").build());
        TrendTopic c = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("c").primaryPlatform(Platform.HACKERNEWS).category("AI").build());

        a.setDetectedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        b.setDetectedAt(LocalDateTime.of(2026, 1, 2, 0, 0));
        c.setDetectedAt(LocalDateTime.of(2026, 1, 3, 0, 0));
        topicRepository.flush();
        entityManager.clear();

        Pageable byDetectedAt = PageRequest.of(0, 10,
            Sort.by(Sort.Direction.DESC, "detectedAt").and(Sort.by(Sort.Direction.DESC, "id")));

        assertThat(topicRepository.search(null, null, null, byDetectedAt).getContent())
            .extracting(TrendTopic::getTopic)
            .containsExactly("c", "b", "a");
        assertThat(topicRepository.search(Platform.REDDIT, null, null, byDetectedAt).getContent())
            .extracting(TrendTopic::getTopic)
            .containsExactly("b", "a");
        assertThat(topicRepository.search(null, "AI", null, byDetectedAt).getContent())
            .extracting(TrendTopic::getTopic)
            .containsExactly("c", "b");
        assertThat(topicRepository.search(null, null, LocalDateTime.of(2026, 1, 1, 12, 0), byDetectedAt).getContent())
            .extracting(TrendTopic::getTopic)
            .containsExactly("c", "b");
    }

    @Test
    void trendSearchShowsNullPlatformOnlyWithoutFilter() {
        TrendTopic unknown = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("unknown").primaryPlatform(null).category("Other").trendScore(0.5).build());
        entityManager.clear();

        var unfiltered = topicRepository.search(
            null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));
        var filtered = topicRepository.search(
            Platform.REDDIT, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));

        assertThat(unfiltered.getContent()).extracting(TrendTopic::getId).contains(unknown.getId());
        assertThat(filtered.getContent()).isEmpty();
    }

    @Test
    void prePersistTimestampsAreSet() {
        ScrapedPost savedPost = postRepository.saveAndFlush(post("timestamp-post", Platform.REDDIT, 1));
        TrendAnalysis savedAnalysis = analysisRepository.saveAndFlush(
            TrendAnalysis.builder().rawAnalysis("raw").platform(Platform.REDDIT).postsAnalysis(1).build());
        TrendTopic savedTopic = topicRepository.saveAndFlush(
            TrendTopic.builder().topic("timestamp-topic").primaryPlatform(Platform.REDDIT).build());

        assertThat(savedPost.getScrapedAt()).isNotNull();
        assertThat(savedAnalysis.getAnalyzedAt()).isNotNull();
        assertThat(savedTopic.getDetectedAt()).isNotNull();
    }

    @Test
    void longTextAndLazyAnalysisRelationshipRoundTrip() {
        String longRawAnalysis = "r".repeat(1000);
        String longSummary = "s".repeat(1000);
        String longReasoning = "n".repeat(1000);

        TrendAnalysis analysis = analysisRepository.saveAndFlush(TrendAnalysis.builder()
            .rawAnalysis(longRawAnalysis)
            .platform(Platform.REDDIT)
            .postsAnalysis(1)
            .build());
        TrendTopic topic = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("long-text-topic")
            .summary(longSummary)
            .reasoning(longReasoning)
            .primaryPlatform(Platform.REDDIT)
            .analysis(analysis)
            .build());

        entityManager.clear();

        TrendTopic reloaded = topicRepository.findById(topic.getId()).orElseThrow();

        assertThat(reloaded.getSummary()).hasSize(1000);
        assertThat(reloaded.getPrimaryPlatform()).isEqualTo(Platform.REDDIT);
        assertThat(reloaded.getAnalysis().getRawAnalysis()).hasSize(1000);
        assertThat(reloaded.getAnalysis().getId()).isEqualTo(analysis.getId());
    }

    private ScrapedPost post(String externalId, Platform platform, int score) {
        return ScrapedPost.builder()
            .externalId(externalId)
            .platform(platform)
            .score(score)
            .title("title-" + externalId)
            .content("content-" + externalId)
            .url("https://example.com/" + externalId)
            .author("author-" + externalId)
            .subReddit("java")
            .build();
    }

    private void setScrapedAt(ScrapedPost post, LocalDateTime scrapedAt) {
        entityManager.createQuery(
                "update ScrapedPost p set p.scrapedAt = :scrapedAt where p.id = :id")
            .setParameter("scrapedAt", scrapedAt)
            .setParameter("id", post.getId())
            .executeUpdate();
    }
}
