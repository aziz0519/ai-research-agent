# Phase 3 API DTOs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace entity responses with bounded DTO responses, add pagination and whitelisted filtering, and add the trend detail endpoint the Phase 4 dashboard needs.

**Architecture:** Controllers parse and validate query parameters into clean service arguments, services map entities to records inside read-only transactions, and repositories own explicit JPQL for the two paged searches and the stats grouping. Mappers are static utilities so the mapping rules have one home and no Spring wiring.

**Tech Stack:** Java 17, Spring Boot 4.0.6, Spring Data JPA, H2 for the fast suite, Postgres 17 with Testcontainers for integration tests, JUnit 6, Mockito, MockMvc.

**Spec:** `docs/superpowers/specs/2026-12-02-phase-3-api-dtos-design.md`

## Global Constraints

- Every `/api/**` response is a DTO record, never a JPA entity.
- List endpoints default to `page=0` and `size=20`, reject `page < 0`, and clamp `size` to `1..100`.
- Trend filters are `platform`, `category`, and `since` (`all`, `24h`, `7d`).
- Post filters are `platform` and `since`.
- Trend sorts are `trendScore`, `detectedAt`, `mentionCount`; post sorts are `scrapedAt`, `score`, `postedAt`.
- Both lists break sort ties on `id` descending.
- `signalPercent` is `round(trendScore * 100)` clamped to `0..100`.
- Timestamps are ISO-8601 local date-times written by the MVC Jackson defaults, for example `2026-12-02T08:00:00`.
- `spring.jpa.open-in-view` must be `false`.
- No new tables, columns, indexes, or Flyway migrations.
- `.\mvnw.cmd test` stays Docker-free; `.\mvnw.cmd verify` needs Docker.
- Use one full sentence per line in Markdown files and never use the em dash.

## Review Focus

- Invalid query values (`page=abc`, `platform=foo`, `since=yesterday`, `sort=nope`, `direction=sideways`) must return `400` with the parameter named, never `500`.
  Tested in Task 3 and Task 5.
- A page past the last page must return `200` with empty `content` and the real totals, never `404` or `500`.
  Tested in Task 3 and Task 5.
- Malformed `samplePostIds` (null, blank, spaces, duplicates, trailing commas) must produce a deterministic related-post list without throwing.
  Tested in Task 4.
- The same external id stored on several platforms must resolve to the trend's primary platform when possible, otherwise the most recently scraped row.
  Tested in Task 4 and Task 9.
- Content previews at 279, 280, and 281 characters, plus null and blank content, must follow the 280-character rule.
  Tested in Task 1.

---

### Task 1: DTO records and mappers

**Files:**
- Create: `src/main/java/com/aziz0519/aiagent/dto/PageResponse.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/TrendSummary.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/TrendDetail.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/RelatedPost.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/PostSummary.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/StatsResponse.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/RunCycleResponse.java`
- Create: `src/main/java/com/aziz0519/aiagent/dto/ApiError.java`
- Create: `src/main/java/com/aziz0519/aiagent/mapper/TrendMapper.java`
- Create: `src/main/java/com/aziz0519/aiagent/mapper/PostMapper.java`
- Test: `src/test/java/com/aziz0519/aiagent/dto/PageResponseTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/mapper/TrendMapperTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/mapper/PostMapperTest.java`

**Interfaces:**
- Consumes: `TrendTopic`, `ScrapedPost`, `Platform`, `Page<T>`.
- Produces:
  - `PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages)` with `public static <T> PageResponse<T> from(Page<T> page)`.
  - `TrendSummary(Long id, String topic, String summary, String category, int mentionCount, double trendScore, int signalPercent, Platform primaryPlatform, LocalDateTime detectedAt)`.
  - `TrendDetail(Long id, String topic, String summary, String category, int mentionCount, double trendScore, int signalPercent, Platform primaryPlatform, LocalDateTime detectedAt, String reasoning, Long analysisId, List<RelatedPost> relatedPosts, List<String> unresolvedRelatedIds)`.
  - `RelatedPost(Long id, String externalId, Platform platform, String title, String url, String author, int score, int commentCount, String subReddit, LocalDateTime postedAt, LocalDateTime scrapedAt)`.
  - `PostSummary(Long id, Platform platform, String externalId, String title, String url, String author, int score, int commentCount, String subReddit, String contentPreview, LocalDateTime postedAt, LocalDateTime scrapedAt)`.
  - `StatsResponse(long totalPosts, Map<Platform, Long> postsByPlatform, long activeTrends, long totalTrends, LocalDateTime lastAnalysisAt, Map<Platform, LocalDateTime> lastScrapedAtByPlatform)`.
  - `RunCycleResponse(Map<Platform, Integer> scrapeResults, int analyzedPosts, Long analysisId)`.
  - `ApiError(LocalDateTime timestamp, int status, String error, String message, String path)`.
  - `TrendMapper.toSummary(TrendTopic)`, `TrendMapper.toDetail(TrendTopic, List<RelatedPost>, List<String>)`, `TrendMapper.toRelatedPost(ScrapedPost)`, `TrendMapper.signalPercent(double)`.
  - `PostMapper.toSummary(ScrapedPost)`, `PostMapper.preview(String)`.

- [ ] **Step 1: Write the failing tests**

`PageResponseTest`:

```java
package com.aziz0519.aiagent.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class PageResponseTest {

    @Test
    void mapsPageMetadata() {
        PageResponse<String> response = PageResponse.from(
            new PageImpl<>(List.of("only"), PageRequest.of(1, 2), 5));

        assertThat(response.content()).containsExactly("only");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    void emptyPageHasZeroTotalPages() {
        PageResponse<String> response = PageResponse.from(
            new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }
}
```

`TrendMapperTest`:

```java
package com.aziz0519.aiagent.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendTopic;

class TrendMapperTest {

    @Test
    void signalPercentRoundsAndClamps() {
        assertThat(TrendMapper.signalPercent(0.924)).isEqualTo(92);
        assertThat(TrendMapper.signalPercent(-0.5)).isZero();
        assertThat(TrendMapper.signalPercent(1.5)).isEqualTo(100);
    }

    @Test
    void mapsTrendSummaryWithNullablePlatform() {
        TrendTopic topic = TrendTopic.builder()
            .id(12L)
            .topic("AI code review tools")
            .summary("Teams are adopting agents that review pull requests.")
            .category("DevTools")
            .mentionCount(14)
            .trendScore(0.92)
            .primaryPlatform(null)
            .detectedAt(LocalDateTime.of(2026, 12, 2, 6, 0))
            .build();

        TrendSummary summary = TrendMapper.toSummary(topic);

        assertThat(summary.id()).isEqualTo(12L);
        assertThat(summary.signalPercent()).isEqualTo(92);
        assertThat(summary.primaryPlatform()).isNull();
        assertThat(summary.detectedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 6, 0));
    }

    @Test
    void mapsRelatedPostFields() {
        ScrapedPost post = ScrapedPost.builder()
            .id(55L)
            .externalId("1abc23")
            .platform(Platform.REDDIT)
            .title("We replaced manual code review with an agent")
            .url("https://reddit.com/r/programming/comments/1abc23")
            .author("someone")
            .score(312)
            .commentCount(47)
            .subReddit("programming")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();

        var related = TrendMapper.toRelatedPost(post);

        assertThat(related.id()).isEqualTo(55L);
        assertThat(related.externalId()).isEqualTo("1abc23");
        assertThat(related.platform()).isEqualTo(Platform.REDDIT);
        assertThat(related.commentCount()).isEqualTo(47);
        assertThat(related.subReddit()).isEqualTo("programming");
    }

    @Test
    void detailIncludesReasoningAndAnalysisIdOrNull() {
        TrendTopic withAnalysis = TrendTopic.builder()
            .id(12L)
            .topic("topic")
            .reasoning("why")
            .analysis(TrendAnalysis.builder().id(7L).build())
            .build();

        TrendDetail detail = TrendMapper.toDetail(withAnalysis, List.of(), List.of("missing"));

        assertThat(detail.reasoning()).isEqualTo("why");
        assertThat(detail.analysisId()).isEqualTo(7L);
        assertThat(detail.unresolvedRelatedIds()).containsExactly("missing");

        TrendTopic withoutAnalysis = TrendTopic.builder().id(13L).topic("topic").build();

        assertThat(TrendMapper.toDetail(withoutAnalysis, List.of(), List.of()).analysisId()).isNull();
    }
}
```

Add `TrendDetail` and `TrendAnalysis` to the imports in that test file.

`PostMapperTest`:

```java
package com.aziz0519.aiagent.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;

class PostMapperTest {

    @Test
    void previewKeepsContentAtTheBoundary() {
        assertThat(PostMapper.preview("a".repeat(279))).hasSize(279);
        assertThat(PostMapper.preview("a".repeat(280))).hasSize(280);
        assertThat(PostMapper.preview("a".repeat(281))).hasSize(280);
    }

    @Test
    void previewIsNullForNullOrBlankContent() {
        assertThat(PostMapper.preview(null)).isNull();
        assertThat(PostMapper.preview("   ")).isNull();
    }

    @Test
    void mapsPostFields() {
        ScrapedPost post = ScrapedPost.builder()
            .id(55L).externalId("1abc23").platform(Platform.REDDIT)
            .title("title").url("https://example.com").author("someone")
            .score(312).commentCount(47).subReddit("programming")
            .content("body")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();

        PostSummary summary = PostMapper.toSummary(post);

        assertThat(summary.id()).isEqualTo(55L);
        assertThat(summary.externalId()).isEqualTo("1abc23");
        assertThat(summary.platform()).isEqualTo(Platform.REDDIT);
        assertThat(summary.contentPreview()).isEqualTo("body");
        assertThat(summary.commentCount()).isEqualTo(47);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=PageResponseTest,TrendMapperTest,PostMapperTest" test`

Expected: test compilation fails because the `dto` and `mapper` classes do not exist.

- [ ] **Step 3: Implement the records and mappers**

Add the records exactly as listed in Interfaces.
Mappers are final utility classes with private constructors.
`TrendMapper.signalPercent` returns `(int) Math.round(Math.max(0.0, Math.min(1.0, score)) * 100)`.
`TrendMapper.toDetail` reads `topic.getAnalysis().getId()` and returns `null` when the analysis is null.
`PostMapper.preview` returns `null` for null or blank content, the content unchanged when it has at most 280 Unicode code points, and the first 280 code points otherwise, using `offsetByCodePoints` to find the substring boundary.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=PageResponseTest,TrendMapperTest,PostMapperTest" test`

Expected: `BUILD SUCCESS`, three test classes pass.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/dto src/main/java/com/aziz0519/aiagent/mapper src/test/java/com/aziz0519/aiagent/dto src/test/java/com/aziz0519/aiagent/mapper
git commit -m "feat: add API DTOs and entity mappers"
```

---

### Task 2: Stats endpoint

**Files:**
- Create: `src/main/java/com/aziz0519/aiagent/config/ClockConfig.java`
- Create: `src/main/java/com/aziz0519/aiagent/controller/StatsController.java`
- Modify: `src/main/java/com/aziz0519/aiagent/service/TrendService.java`
- Modify: `src/main/java/com/aziz0519/aiagent/controller/TrendController.java`
- Modify: `src/main/java/com/aziz0519/aiagent/repository/TrendTopicRepository.java`
- Modify: `src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java`
- Modify: `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`
- Test: `src/test/java/com/aziz0519/aiagent/service/TrendServiceTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/controller/StatsControllerTest.java`

**Interfaces:**
- Consumes: `StatsResponse` from Task 1.
- Produces:
  - `ClockConfig.clock()` returning `Clock.systemDefaultZone()`.
  - `TrendService.getStats()` returning `StatsResponse`.
  - `ScrapedPostRepository.countByPlatform(Platform)` returning `long`.
  - `ScrapedPostRepository.findLastScrapedAtByPlatform()` returning `List<ScrapedPostRepository.PlatformLastScraped>`.
  - `ScrapedPostRepository.PlatformLastScraped` with `getPlatform()` and `getLastScrapedAt()`.
  - `TrendTopicRepository.countByDetectedAtAfter(LocalDateTime)` returning `long`.

- [ ] **Step 1: Write the failing tests**

`TrendServiceTest`:

```java
package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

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
    void statsIncludeEveryPlatformAndOnlyKnownScrapeTimes() {
        when(scrapedPostRepository.count()).thenReturn(10L);
        when(scrapedPostRepository.countByPlatform(Platform.REDDIT)).thenReturn(6L);
        when(scrapedPostRepository.countByPlatform(Platform.HACKERNEWS)).thenReturn(4L);
        when(scrapedPostRepository.countByPlatform(Platform.PRODUCTHUNT)).thenReturn(0L);
        when(scrapedPostRepository.findLastScrapedAtByPlatform()).thenReturn(List.of(
            new PlatformLastScrapedRow(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 11, 0))));
        when(trendTopicRepository.count()).thenReturn(7L);
        when(trendTopicRepository.countByDetectedAtAfter(LocalDateTime.of(2026, 12, 1, 12, 0)))
            .thenReturn(3L);
        when(trendAnalysisRepository.findTopByOrderByAnalyzedAtDesc()).thenReturn(Optional.empty());

        StatsResponse stats = service.getStats();

        assertThat(stats.totalPosts()).isEqualTo(10L);
        assertThat(stats.postsByPlatform())
            .containsEntry(Platform.REDDIT, 6L)
            .containsEntry(Platform.HACKERNEWS, 4L)
            .containsEntry(Platform.PRODUCTHUNT, 0L);
        assertThat(stats.activeTrends()).isEqualTo(3L);
        assertThat(stats.totalTrends()).isEqualTo(7L);
        assertThat(stats.lastAnalysisAt()).isNull();
        assertThat(stats.lastScrapedAtByPlatform())
            .containsOnlyKeys(Platform.REDDIT)
            .containsEntry(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 11, 0));
    }

    @Test
    void statsUseTheRealLastAnalysisTime() {
        when(scrapedPostRepository.count()).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.REDDIT)).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.HACKERNEWS)).thenReturn(0L);
        when(scrapedPostRepository.countByPlatform(Platform.PRODUCTHUNT)).thenReturn(0L);
        when(scrapedPostRepository.findLastScrapedAtByPlatform()).thenReturn(List.of());
        when(trendTopicRepository.count()).thenReturn(0L);
        when(trendTopicRepository.countByDetectedAtAfter(LocalDateTime.of(2026, 12, 1, 12, 0)))
            .thenReturn(0L);
        when(trendAnalysisRepository.findTopByOrderByAnalyzedAtDesc())
            .thenReturn(Optional.of(com.aziz0519.aiagent.model.TrendAnalysis.builder()
                .id(7L)
                .analyzedAt(LocalDateTime.of(2026, 12, 2, 8, 0))
                .build()));

        StatsResponse stats = service.getStats();

        assertThat(stats.lastAnalysisAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 8, 0));
    }

    private record PlatformLastScrapedRow(Platform platform, LocalDateTime lastScrapedAt)
        implements ScrapedPostRepository.PlatformLastScraped {

        @Override
        public Platform getPlatform() {
            return platform;
        }

        @Override
        public LocalDateTime getLastScrapedAt() {
            return lastScrapedAt;
        }
    }
}
```

`StatsControllerTest`:

```java
package com.aziz0519.aiagent.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.service.TrendService;

@WebMvcTest(StatsController.class)
class StatsControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean TrendService trendService;

    @Test
    void returnsStatsWithIsoTimestamps() throws Exception {
        when(trendService.getStats()).thenReturn(new StatsResponse(
            10L,
            Map.of(Platform.REDDIT, 6L, Platform.HACKERNEWS, 4L, Platform.PRODUCTHUNT, 0L),
            3L,
            7L,
            LocalDateTime.of(2026, 12, 2, 8, 0),
            Map.of(Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 7, 59, 12))));

        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalPosts").value(10))
            .andExpect(jsonPath("$.postsByPlatform.REDDIT").value(6))
            .andExpect(jsonPath("$.postsByPlatform.PRODUCTHUNT").value(0))
            .andExpect(jsonPath("$.activeTrends").value(3))
            .andExpect(jsonPath("$.totalTrends").value(7))
            .andExpect(jsonPath("$.lastAnalysisAt").value("2026-12-02T08:00:00"))
            .andExpect(jsonPath("$.lastScrapedAtByPlatform.REDDIT").value("2026-12-02T07:59:12"));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=TrendServiceTest,StatsControllerTest" test`

Expected: test compilation fails because `TrendService.getStats`, `StatsController`, `ClockConfig`, and the new repository methods do not exist.

- [ ] **Step 3: Implement the stats path**

Add `ClockConfig` with a single `@Bean Clock clock()` returning `Clock.systemDefaultZone()`.
Add `getStats()` to `TrendService` with `@Transactional(readOnly = true)`.
Declare the new `private final Clock clock;` field after the three repositories so the Lombok constructor order matches `TrendServiceTest`.
Build `postsByPlatform` as an `EnumMap` by calling `countByPlatform` for every `Platform.values()` entry.
Count active trends with `countByDetectedAtAfter(LocalDateTime.now(clock).minusHours(24))`.
Map `findTopByOrderByAnalyzedAtDesc()` to its `analyzedAt` or `null`.
Fill `lastScrapedAtByPlatform` from `findLastScrapedAtByPlatform()`.
Remove `getDashboardStats()` from `TrendService` and let the compiler report any import that becomes unused.
Remove `@GetMapping("/stats")` from `TrendController`.
Change `countByPlatform` to return `long` and update `PostgresRepositoryIT` to assert `2L` directly.
Add `countByDetectedAtAfter` to `TrendTopicRepository`.
Add the last-scraped grouping method and its nested projection to `ScrapedPostRepository` exactly as follows:

```java
interface PlatformLastScraped {

    Platform getPlatform();

    LocalDateTime getLastScrapedAt();
}

@Query("""
    select p.platform as platform, max(p.scrapedAt) as lastScrapedAt
    from ScrapedPost p
    group by p.platform
    """)
List<PlatformLastScraped> findLastScrapedAtByPlatform();
```

Add `StatsController` at `/api/stats` with a single `@GetMapping` returning `trendService.getStats()`.
The `StatsController` method signature is `public StatsResponse getStats()`, with no `ResponseEntity` wrapper.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=TrendServiceTest,StatsControllerTest" test`

Expected: both unit test classes pass. Run `PostgresRepositoryIT` through the `verify` lifecycle in Task 9.

Then run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/config/ClockConfig.java src/main/java/com/aziz0519/aiagent/controller/StatsController.java src/main/java/com/aziz0519/aiagent/controller/TrendController.java src/main/java/com/aziz0519/aiagent/service/TrendService.java src/main/java/com/aziz0519/aiagent/repository src/test/java/com/aziz0519/aiagent
git commit -m "feat: add typed stats endpoint"
```

---

### Task 3: Trends list endpoint with paging and filters

**Files:**
- Create: `src/main/java/com/aziz0519/aiagent/query/Since.java`
- Create: `src/main/java/com/aziz0519/aiagent/controller/QueryParams.java`
- Create: `src/main/java/com/aziz0519/aiagent/exception/BadRequestException.java`
- Create: `src/main/java/com/aziz0519/aiagent/exception/GlobalExceptionHandler.java`
- Modify: `src/main/java/com/aziz0519/aiagent/repository/TrendTopicRepository.java`
- Modify: `src/main/java/com/aziz0519/aiagent/service/TrendService.java`
- Modify: `src/main/java/com/aziz0519/aiagent/controller/TrendController.java`
- Test: `src/test/java/com/aziz0519/aiagent/query/SinceTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/service/TrendServiceTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/controller/TrendControllerTest.java`

**Interfaces:**
- Consumes: `TrendSummary`, `PageResponse`, `TrendService`, `TrendTopicRepository`.
- Produces:
  - `Since` with `ALL`, `LAST_24_HOURS`, `LAST_7_DAYS` and `LocalDateTime cutoff(Clock clock)`.
  - `QueryParams.platform(String)`, `QueryParams.text(String)`, `QueryParams.since(String)`, `QueryParams.direction(String)`, `QueryParams.trendSort(String)`, `QueryParams.page(int)`, `QueryParams.size(int)`, `QueryParams.trendPageable(int, int, String, String)`, and the nested `QueryParams.TrendSort` enum.
  - `TrendService.searchTrends(Platform, String, Since, Pageable)` returning `PageResponse<TrendSummary>`.
  - `TrendTopicRepository.search(Platform, String, LocalDateTime, Pageable)` returning `Page<TrendTopic>`.

- [ ] **Step 1: Write the failing tests**

`SinceTest`:

```java
package com.aziz0519.aiagent.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class SinceTest {

    private static final Clock CLOCK = Clock.fixed(
        LocalDateTime.of(2026, 12, 2, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
        ZoneId.systemDefault());

    @Test
    void computesCutoffs() {
        assertThat(Since.ALL.cutoff(CLOCK)).isNull();
        assertThat(Since.LAST_24_HOURS.cutoff(CLOCK)).isEqualTo(LocalDateTime.of(2026, 12, 1, 12, 0));
        assertThat(Since.LAST_7_DAYS.cutoff(CLOCK)).isEqualTo(LocalDateTime.of(2026, 11, 25, 12, 0));
    }
}
```

Extend `TrendServiceTest` with:

```java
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
```

`TrendControllerTest`:

```java
package com.aziz0519.aiagent.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.TrendService;

@WebMvcTest(TrendController.class)
class TrendControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean TrendService trendService;

    @Test
    void defaultsToFirstPageOfTwentySortedByScore() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/trends"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(isNull(), isNull(), eq(Since.ALL), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.DESC, "trendScore"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void parsesAllFiltersAndSorts() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 2, 10, 0, 0));

        mockMvc.perform(get("/api/trends")
                .param("page", "2")
                .param("size", "10")
                .param("platform", "reddit")
                .param("category", "DevTools")
                .param("since", "24h")
                .param("sort", "mentionCount")
                .param("direction", "asc"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(
            eq(Platform.REDDIT), eq("DevTools"), eq(Since.LAST_24_HOURS), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.ASC, "mentionCount"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void clampsOversizedPageSize() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 100, 0, 0));

        mockMvc.perform(get("/api/trends").param("size", "500"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(any(), any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void clampsZeroPageSizeToOne() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 1, 0, 0));

        mockMvc.perform(get("/api/trends").param("size", "0"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(any(), any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(1);
    }

    @Test
    void pagePastTheEndIsStillOk() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 9, 20, 1, 1));

        mockMvc.perform(get("/api/trends").param("page", "9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void invalidPlatformReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("platform", "foo"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Invalid value 'foo' for parameter 'platform'"))
            .andExpect(jsonPath("$.path").value("/api/trends"));
    }

    @Test
    void invalidSinceReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("since", "yesterday"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'yesterday' for parameter 'since'"));
    }

    @Test
    void invalidSortReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("sort", "nope"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'nope' for parameter 'sort'"));
    }

    @Test
    void invalidDirectionReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("direction", "sideways"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'sideways' for parameter 'direction'"));
    }

    @Test
    void negativePageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("page", "-1"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Parameter 'page' must be greater than or equal to 0"));
    }

    @Test
    void nonNumericPageReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("page", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'page'"));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=SinceTest,TrendServiceTest,TrendControllerTest" test`

Expected: test compilation fails because `Since`, `QueryParams`, the repository search, and the service search do not exist.

- [ ] **Step 3: Implement the list path**

`Since.cutoff` returns `null` for `ALL`, `now.minusHours(24)` for `LAST_24_HOURS`, and `now.minusDays(7)` for `LAST_7_DAYS`, using `LocalDateTime.now(clock)`.

`QueryParams` is a public final utility class.
`platform` returns `null` for null or blank, otherwise `Platform.valueOf(value.trim().toUpperCase(Locale.ROOT))`, and a `BadRequestException` with `Invalid value '<raw>' for parameter 'platform'` when conversion fails.
`text` returns the trimmed value, or `null` when null or blank.
`since` maps `all`, `24h`, and `7d` case-insensitively, defaults null or blank to `ALL`, and rejects anything else.
`direction` maps `asc` and `desc` case-insensitively, defaults null or blank to `DESC`, and rejects anything else.
`trendSort` maps `trendScore`, `detectedAt`, and `mentionCount` case-insensitively, defaults null or blank to `TREND_SCORE`, and rejects anything else.
`page` rejects values below `0`.
`size` clamps to `1..100`.
`trendPageable` first normalizes its inputs with `int normalizedPage = page(page)` and `int normalizedSize = size(size)`, then builds `PageRequest.of(normalizedPage, normalizedSize, Sort.by(direction, trendSort.property()).and(Sort.by(DESC, "id")))`.

Add `BadRequestException` with a single `String message` constructor.
Add `GlobalExceptionHandler` with `@RestControllerAdvice`, handling `BadRequestException` and `MethodArgumentTypeMismatchException` with a `400` `ApiError`.
The type-mismatch message is `Invalid value '<value>' for parameter '<name>'`.
Each handler takes an `HttpServletRequest`, sets `timestamp` to `LocalDateTime.now()`, sets `error` to `"Bad Request"`, and sets `path` to `request.getRequestURI()`.
For the type-mismatch case, `<value>` is `ex.getValue()` and `<name>` is `ex.getName()`.

Add `TrendTopicRepository.search` with the exact JPQL:

```java
@Query("""
    select t from TrendTopic t
    where (:platform is null or t.primaryPlatform = :platform)
      and (:category is null or t.category = :category)
      and (:detectedAfter is null or t.detectedAt >= :detectedAfter)
    """)
Page<TrendTopic> search(
    @Param("platform") Platform platform,
    @Param("category") String category,
    @Param("detectedAfter") LocalDateTime detectedAfter,
    Pageable pageable);
```

Add `TrendService.searchTrends` with `@Transactional(readOnly = true)`, calling `search` with `since.cutoff(clock)` and returning `PageResponse.from(page.map(TrendMapper::toSummary))`.

The `TrendController` list method is:

```java
@GetMapping
public PageResponse<TrendSummary> searchTrends(
    @RequestParam(name = "page", defaultValue = "0") int page,
    @RequestParam(name = "size", defaultValue = "20") int size,
    @RequestParam(name = "platform", required = false) String platform,
    @RequestParam(name = "category", required = false) String category,
    @RequestParam(name = "since", required = false) String since,
    @RequestParam(name = "sort", required = false) String sort,
    @RequestParam(name = "direction", required = false) String direction) {
    Pageable pageable = QueryParams.trendPageable(page, size, sort, direction);
    return this.trendService.searchTrends(
        QueryParams.platform(platform),
        QueryParams.text(category),
        QueryParams.since(since),
        pageable);
}
```

Remove `getTopTrends`, `getLatestTrends`, `getTrendsByCategory`, and `getTrendsByPlatform` from `TrendService`.
Remove the four matching derived queries from `TrendTopicRepository`.
Replace the `TrendController` list method with the parameterized version and remove `/latest`, `/category/{category}`, and `/platform/{platform}`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=SinceTest,TrendServiceTest,TrendControllerTest" test`

Expected: `BUILD SUCCESS`.

Then run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/query src/main/java/com/aziz0519/aiagent/controller src/main/java/com/aziz0519/aiagent/exception src/main/java/com/aziz0519/aiagent/repository/TrendTopicRepository.java src/main/java/com/aziz0519/aiagent/service/TrendService.java src/test/java/com/aziz0519/aiagent
git commit -m "feat: page and filter the trends list"
```

---

### Task 4: Trend detail endpoint

**Files:**
- Create: `src/main/java/com/aziz0519/aiagent/exception/ResourceNotFoundException.java`
- Modify: `src/main/java/com/aziz0519/aiagent/exception/GlobalExceptionHandler.java`
- Modify: `src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java`
- Modify: `src/main/java/com/aziz0519/aiagent/service/TrendService.java`
- Modify: `src/main/java/com/aziz0519/aiagent/controller/TrendController.java`
- Test: `src/test/java/com/aziz0519/aiagent/service/TrendServiceTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/controller/TrendControllerTest.java`

**Interfaces:**
- Consumes: `TrendDetail`, `RelatedPost`, `TrendMapper.toDetail`, `TrendMapper.toRelatedPost`, `ScrapedPostRepository`.
- Produces:
  - `ScrapedPostRepository.findByExternalIdIn(Collection<String>)` returning `List<ScrapedPost>`.
  - `TrendService.getTrendDetail(long id)` returning `TrendDetail`.
  - `ResourceNotFoundException(String message)`.
  - `GET /api/trends/{id}` returning `TrendDetail`.

- [ ] **Step 1: Write the failing tests**

Add to `TrendServiceTest`:

```java
@Test
void detailPrefersPrimaryPlatformAndKeepsUnresolvedIds() {
    TrendTopic topic = TrendTopic.builder()
        .id(12L).topic("AI code review").primaryPlatform(Platform.REDDIT)
        .samplePostIds("a,b,missing,a").trendScore(0.9)
        .build();
    when(trendTopicRepository.findById(12L)).thenReturn(Optional.of(topic));
    when(scrapedPostRepository.findByExternalIdIn(List.of("a", "b", "missing")))
        .thenReturn(List.of(
            post(2L, "a", Platform.HACKERNEWS, LocalDateTime.of(2026, 12, 2, 5, 0)),
            post(1L, "a", Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 1, 0)),
            post(3L, "b", Platform.HACKERNEWS, LocalDateTime.of(2026, 12, 2, 3, 0))));

    TrendDetail detail = service.getTrendDetail(12L);

    assertThat(detail.relatedPosts()).extracting(RelatedPost::externalId)
        .containsExactly("a", "b");
    assertThat(detail.relatedPosts().get(0).id()).isEqualTo(1L);
    assertThat(detail.unresolvedRelatedIds()).containsExactly("missing");
}

@Test
void detailUsesMostRecentRowWhenPlatformIsUnknown() {
    TrendTopic topic = TrendTopic.builder()
        .id(12L).topic("topic").primaryPlatform(null).samplePostIds("a")
        .build();
    when(trendTopicRepository.findById(12L)).thenReturn(Optional.of(topic));
    when(scrapedPostRepository.findByExternalIdIn(List.of("a")))
        .thenReturn(List.of(
            post(1L, "a", Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 1, 0)),
            post(2L, "a", Platform.HACKERNEWS, LocalDateTime.of(2026, 12, 2, 5, 0))));

    TrendDetail detail = service.getTrendDetail(12L);

    assertThat(detail.relatedPosts()).extracting(RelatedPost::id).containsExactly(2L);
}

@Test
void detailHandlesNullAndBlankSampleIds() {
    TrendTopic topic = TrendTopic.builder().id(12L).topic("topic").samplePostIds(" , ,").build();
    when(trendTopicRepository.findById(12L)).thenReturn(Optional.of(topic));

    TrendDetail detail = service.getTrendDetail(12L);

    assertThat(detail.relatedPosts()).isEmpty();
    assertThat(detail.unresolvedRelatedIds()).isEmpty();
}

@Test
void detailReportsMissingTrend() {
    when(trendTopicRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getTrendDetail(99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("Trend 99 not found");
}
```

Add this helper to `TrendServiceTest`:

```java
private ScrapedPost post(Long id, String externalId, Platform platform, LocalDateTime scrapedAt) {
    return ScrapedPost.builder()
        .id(id).externalId(externalId).platform(platform)
        .title("title-" + id).scrapedAt(scrapedAt).build();
}
```

Add to `TrendControllerTest`:

```java
@Test
void detailReturnsResolvedPosts() throws Exception {
    when(trendService.getTrendDetail(12L)).thenReturn(new TrendDetail(
        12L, "AI code review", "summary", "DevTools", 14, 0.92, 92,
        Platform.REDDIT, LocalDateTime.of(2026, 12, 2, 6, 0),
        "reasoning", 7L,
        List.of(new RelatedPost(55L, "1abc23", Platform.REDDIT, "title",
            "https://example.com", "author", 312, 47, "programming",
            LocalDateTime.of(2026, 12, 1, 22, 10), LocalDateTime.of(2026, 12, 2, 3, 0))),
        List.of("2def45")));

    mockMvc.perform(get("/api/trends/12"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(12))
        .andExpect(jsonPath("$.signalPercent").value(92))
        .andExpect(jsonPath("$.analysisId").value(7))
        .andExpect(jsonPath("$.relatedPosts[0].externalId").value("1abc23"))
        .andExpect(jsonPath("$.unresolvedRelatedIds[0]").value("2def45"))
        .andExpect(jsonPath("$.detectedAt").value("2026-12-02T06:00:00"));
}

@Test
void detailReturnsNotFoundForMissingTrend() throws Exception {
    when(trendService.getTrendDetail(99L)).thenThrow(new ResourceNotFoundException("Trend 99 not found"));

    mockMvc.perform(get("/api/trends/99"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.message").value("Trend 99 not found"))
        .andExpect(jsonPath("$.path").value("/api/trends/99"));
}
```

Add imports for `TrendDetail`, `RelatedPost`, `ResourceNotFoundException`, and `assertThatThrownBy` to the two test classes.
Import `TrendDetail`, `RelatedPost`, `ScrapedPost`, `Since`, and `TrendSummary` in `TrendServiceTest`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=TrendServiceTest,TrendControllerTest" test`

Expected: test compilation fails because `getTrendDetail`, `findByExternalIdIn`, `ResourceNotFoundException`, and the detail DTO constructor usage are missing.

- [ ] **Step 3: Implement the detail path**

Add `findByExternalIdIn(Collection<String> externalIds)` to `ScrapedPostRepository`.
Add `@Transactional(readOnly = true)` `getTrendDetail` to `TrendService`.
Parse `samplePostIds` by splitting on `,`, trimming each part, dropping empties, and removing duplicates while preserving order.
Keep the deduplicated result as a `List<String>` and pass that list to `findByExternalIdIn`, so argument equality in the tests and callers stays unambiguous.
Return empty lists without a repository call when no ids remain.
Group matches by `externalId`.
For each id, choose a candidate on `topic.getPrimaryPlatform()` first.
Otherwise choose the candidate with the greatest `scrapedAt`, treating a null `scrapedAt` as older than any non-null value, and break remaining ties on the greatest `id`.
Collect the chosen rows as `RelatedPost` and the ids with no candidates as `unresolvedRelatedIds`.
Build the response with `TrendMapper.toDetail`.
Add `ResourceNotFoundException` and a `404` handler to `GlobalExceptionHandler`.
The `404` handler sets `error` to `"Not Found"`, `status` to `404`, `message` to the exception message, and the same `timestamp`/`path` rules as the `400` handlers.
Add `@GetMapping("/{id}")` to `TrendController` with signature `public TrendDetail getTrendDetail(@PathVariable("id") long id)` returning `trendService.getTrendDetail(id)`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=TrendServiceTest,TrendControllerTest" test`

Expected: `BUILD SUCCESS`.

Then run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/exception src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java src/main/java/com/aziz0519/aiagent/service/TrendService.java src/main/java/com/aziz0519/aiagent/controller/TrendController.java src/test/java/com/aziz0519/aiagent
git commit -m "feat: add trend detail with resolved related posts"
```

---

### Task 5: Posts list endpoint

**Files:**
- Create: `src/main/java/com/aziz0519/aiagent/service/PostService.java`
- Create: `src/main/java/com/aziz0519/aiagent/controller/PostController.java`
- Modify: `src/main/java/com/aziz0519/aiagent/controller/QueryParams.java`
- Modify: `src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java`
- Modify: `src/main/java/com/aziz0519/aiagent/controller/ScrapeController.java`
- Modify: `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`
- Test: `src/test/java/com/aziz0519/aiagent/service/PostServiceTest.java`
- Test: `src/test/java/com/aziz0519/aiagent/controller/PostControllerTest.java`

**Interfaces:**
- Consumes: `PageResponse`, `PostSummary`, `PostMapper`, `Since`, `QueryParams`, `ScrapedPostRepository`.
- Produces:
  - `QueryParams.PostSort` and `QueryParams.postPageable(int, int, String, String)`.
  - `ScrapedPostRepository.search(Platform, LocalDateTime, Pageable)` returning `Page<ScrapedPost>`.
  - `PostService.listPosts(Platform, Since, Pageable)` returning `PageResponse<PostSummary>`.
  - `GET /api/posts` returning `PageResponse<PostSummary>`.

- [ ] **Step 1: Write the failing tests**

`PostServiceTest`:

```java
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
```

`PostControllerTest`:

```java
package com.aziz0519.aiagent.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.PostService;

@WebMvcTest(PostController.class)
class PostControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean PostService postService;

    @Test
    void defaultsToFirstPageOfTwentyByScrapedAt() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/posts"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.size").value(20));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(isNull(), eq(Since.ALL), captor.capture());
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.DESC, "scrapedAt"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void parsesFiltersAndSorts() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/posts")
                .param("platform", "hackernews")
                .param("since", "7d")
                .param("sort", "score")
                .param("direction", "asc")
                .param("size", "10"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(eq(Platform.HACKERNEWS), eq(Since.LAST_7_DAYS), captor.capture());
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.ASC, "score"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void pagePastTheEndIsStillOk() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 9, 20, 1, 1));

        mockMvc.perform(get("/api/posts").param("page", "9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void invalidPostSortReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("sort", "nope"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'nope' for parameter 'sort'"));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=PostServiceTest,PostControllerTest" test`

Expected: test compilation fails because `PostService`, `PostController`, and the repository search do not exist.

- [ ] **Step 3: Implement the posts path**

Add `PostSort` and `postPageable` to `QueryParams`, with `scrapedAt`, `score`, and `postedAt` mapping case-insensitively and the same `id` descending tie-break.
Add `ScrapedPostRepository.search` with the exact JPQL:

```java
@Query("""
    select p from ScrapedPost p
    where (:platform is null or p.platform = :platform)
      and (:scrapedAfter is null or p.scrapedAt >= :scrapedAfter)
    """)
Page<ScrapedPost> search(
    @Param("platform") Platform platform,
    @Param("scrapedAfter") LocalDateTime scrapedAfter,
    Pageable pageable);
```

Add `PostService` with `@Transactional(readOnly = true)` `listPosts`, calling `search(platform, since.cutoff(clock), pageable)` and returning `PageResponse.from(page.map(PostMapper::toSummary))`.
Add `PostController` at `/api/posts` with this method:

```java
@GetMapping
public PageResponse<PostSummary> listPosts(
    @RequestParam(name = "page", defaultValue = "0") int page,
    @RequestParam(name = "size", defaultValue = "20") int size,
    @RequestParam(name = "platform", required = false) String platform,
    @RequestParam(name = "since", required = false) String since,
    @RequestParam(name = "sort", required = false) String sort,
    @RequestParam(name = "direction", required = false) String direction) {
    Pageable pageable = QueryParams.postPageable(page, size, sort, direction);
    return this.postService.listPosts(
        QueryParams.platform(platform),
        QueryParams.since(since),
        pageable);
}
```

Remove `@GetMapping("/posts")` from `ScrapeController` and the imports it no longer uses.
Remove `findByPlatformOrderByScrapedAtDesc` and `findTop200ByOrderByScrapedAtDesc` from `ScrapedPostRepository`.
Replace their uses in `PostgresRepositoryIT.derivedQueriesReturnExpectedRows` with `search` calls using `PageRequest.of(0, 10, Sort.by(DESC, "scrapedAt").and(Sort.by(DESC, "id")))`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=PostServiceTest,PostControllerTest" test`

Expected: `BUILD SUCCESS`.

Then run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/service/PostService.java src/main/java/com/aziz0519/aiagent/controller/PostController.java src/main/java/com/aziz0519/aiagent/controller/QueryParams.java src/main/java/com/aziz0519/aiagent/controller/ScrapeController.java src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java src/test/java/com/aziz0519/aiagent
git commit -m "feat: page and filter the posts list"
```

---

### Task 6: Typed scrape responses

**Files:**
- Modify: `src/main/java/com/aziz0519/aiagent/controller/ScrapeController.java`
- Test: `src/test/java/com/aziz0519/aiagent/controller/ScrapeControllerTest.java`

**Interfaces:**
- Consumes: `RunCycleResponse`, `PostSummary`, `PostMapper`, `GlobalExceptionHandler`.
- Produces:
  - `POST /api/scrape/run` returning `RunCycleResponse`.
  - `POST /api/scrape/platform/{platform}` returning `List<PostSummary>`.

- [ ] **Step 1: Write the failing tests**

`ScrapeControllerTest`:

```java
package com.aziz0519.aiagent.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.service.LlmAnalysisService;
import com.aziz0519.aiagent.service.ScrapingOrchestrator;

@WebMvcTest(ScrapeController.class)
class ScrapeControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean ScrapingOrchestrator orchestrator;
    @MockitoBean LlmAnalysisService analysisService;
    @MockitoBean ScrapedPostRepository postRepository;

    @Test
    void runReturnsNullAnalysisIdWhenNothingWasAnalyzed() throws Exception {
        when(orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 3));
        when(postRepository.findAllByScrapedAtAfterOrderByScoreDesc(any())).thenReturn(List.of());

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scrapeResults.REDDIT").value(3))
            .andExpect(jsonPath("$.analyzedPosts").value(0))
            .andExpect(jsonPath("$.analysisId").value(nullValue()));
    }

    @Test
    void runReturnsTheAnalysisId() throws Exception {
        ScrapedPost post = post(1L, "abc", Platform.REDDIT);
        when(orchestrator.scrapeAll()).thenReturn(Map.of(Platform.REDDIT, 1));
        when(postRepository.findAllByScrapedAtAfterOrderByScoreDesc(any())).thenReturn(List.of(post));
        when(analysisService.analyze(List.of(post)))
            .thenReturn(TrendAnalysis.builder().id(12L).rawAnalysis("raw").build());

        mockMvc.perform(post("/api/scrape/run"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.analyzedPosts").value(1))
            .andExpect(jsonPath("$.analysisId").value(12));
    }

    @Test
    void platformScrapeReturnsPostSummaries() throws Exception {
        when(orchestrator.scrapePlatform(Platform.REDDIT))
            .thenReturn(List.of(post(55L, "1abc23", Platform.REDDIT)));

        mockMvc.perform(post("/api/scrape/platform/REDDIT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(55))
            .andExpect(jsonPath("$[0].externalId").value("1abc23"))
            .andExpect(jsonPath("$[0].platform").value("REDDIT"));
    }

    @Test
    void invalidPlatformPathReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(post("/api/scrape/platform/TWITTER"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'TWITTER' for parameter 'platform'"));
    }

    private ScrapedPost post(Long id, String externalId, Platform platform) {
        return ScrapedPost.builder()
            .id(id).externalId(externalId).platform(platform)
            .title("title").content("content").score(10).commentCount(2)
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 0))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `.\mvnw.cmd "-Dtest=ScrapeControllerTest" test`

Expected: the tests fail because the controller still returns a `Map`, entities, and exposes `/api/scrape/posts`.

- [ ] **Step 3: Implement the typed responses**

Change `triggerFullCycle` to return `RunCycleResponse`.
Keep the existing six-hour window and `analysisService.analyze` call.
Use `analysis == null ? null : analysis.getId()`.
Change `scrapePlatform` to return `orchestrator.scrapePlatform(platform).stream().map(PostMapper::toSummary).toList()`.
Delete the `/posts` handler.
Remove unused imports such as `ResponseEntity`, `TrendAnalysis`, and `List` only where the compiler says they are unused.
Confirm the type-mismatch handler from Task 3 produces the 400 body for an invalid path variable.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `.\mvnw.cmd "-Dtest=ScrapeControllerTest" test`

Expected: `BUILD SUCCESS`.

Then run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/controller/ScrapeController.java src/test/java/com/aziz0519/aiagent/controller/ScrapeControllerTest.java
git commit -m "feat: return DTOs from the scrape endpoints"
```

---

### Task 7: Send post identifiers to the LLM

**Files:**
- Modify: `src/main/java/com/aziz0519/aiagent/service/LlmAnalysisService.java`
- Test: `src/test/java/com/aziz0519/aiagent/service/LlmAnalysisServiceTest.java`

**Interfaces:**
- Consumes: `ScrapedPost.getExternalId()`.
- Produces: a prompt line shaped like `[REDDIT id=abc123] (score: 150, comments: 20) Agentic RAG post`.
- Produces: a system-prompt rule that `relatedPostIds` must be copied from the `id=` field.

- [ ] **Step 1: Write the failing assertion**

In `LlmAnalysisServiceTest.sendsChatCompletionsRequestWithBearerAuthAndSystemMessage`, after the existing body assertions, add:

```java
assertThat(body).contains("id=abc123");
assertThat(body).contains("id=def456");
assertThat(body).contains(
    "relatedPostIds must only contain ids copied from the id= field of the posts above");
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `.\mvnw.cmd "-Dtest=LlmAnalysisServiceTest#sendsChatCompletionsRequestWithBearerAuthAndSystemMessage" test`

Expected: FAIL because the prompt does not contain `id=abc123` or the new rule.

- [ ] **Step 3: Implement the prompt change**

Change the post line in `buildPrompt` to:

```java
prompt.append(String.format("[%s id=%s] (score: %d, comments: %d) %s%n",
    post.getPlatform(),
    post.getExternalId(),
    post.getScore(),
    post.getCommentCount(),
    post.getTitle()));
```

Add this line to `SYSTEM_PROMPT` under `Rules:`:

```
    - relatedPostIds must only contain ids copied from the id= field of the posts above
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `.\mvnw.cmd "-Dtest=LlmAnalysisServiceTest" test`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/aziz0519/aiagent/service/LlmAnalysisService.java src/test/java/com/aziz0519/aiagent/service/LlmAnalysisServiceTest.java
git commit -m "fix: include post ids in the analysis prompt"
```

---

### Task 8: Disable open-in-view

**Files:**
- Modify: `src/main/resources/application.yml`
- Modify: `src/test/java/com/aziz0519/aiagent/AiResearchAgentApplicationTests.java`

**Interfaces:**
- Consumes: none.
- Produces: `spring.jpa.open-in-view: false` in the production configuration.

- [ ] **Step 1: Write the failing assertion**

Add to `AiResearchAgentApplicationTests`:

```java
@Autowired
Environment environment;

@Test
void openInViewIsDisabled() {
    assertThat(environment.getProperty("spring.jpa.open-in-view", Boolean.class)).isFalse();
}
```

Add the `org.springframework.core.env.Environment` import.

- [ ] **Step 2: Run the test to verify it fails**

Run: `.\mvnw.cmd "-Dtest=AiResearchAgentApplicationTests#openInViewIsDisabled" test`

Expected: FAIL because the property is absent and the default is `true`.

- [ ] **Step 3: Disable the property**

Add `open-in-view: false` under `spring.jpa` in `src/main/resources/application.yml`.

- [ ] **Step 4: Run the full fast suite**

Run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.
If a lazy-loading exception appears, move that access into the owning `@Transactional` service method or map the entity to a DTO before returning.
Do not add `open-in-view: true` anywhere.

- [ ] **Step 5: Commit**

```bash
git add src/main/resources/application.yml src/test/java/com/aziz0519/aiagent/AiResearchAgentApplicationTests.java
git commit -m "chore: disable open-in-view"
```

---

### Task 9: Postgres coverage for the new queries

**Files:**
- Modify: `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`

**Interfaces:**
- Consumes: `TrendTopicRepository.search`, `ScrapedPostRepository.search`, `countByPlatform`, `findLastScrapedAtByPlatform`, `findByExternalIdIn`.
- Produces: Postgres coverage for nullable filters, sorting, tie-breaks, and platform counts.

- [ ] **Step 1: Write the failing tests**

Add these tests to `PostgresRepositoryIT`:
```java
@Test
void trendSearchFiltersByPlatformCategoryAndDetectedAt() {
    TrendTopic reddit = topicRepository.saveAndFlush(trend("reddit", Platform.REDDIT, "DevTools", 0.9));
    TrendTopic hacker = topicRepository.saveAndFlush(trend("hacker", Platform.HACKERNEWS, "DevTools", 0.8));
    TrendTopic old = topicRepository.saveAndFlush(trend("old", Platform.REDDIT, "Security", 0.95));
    setDetectedAt(reddit, LocalDateTime.of(2026, 12, 2, 6, 0));
    setDetectedAt(hacker, LocalDateTime.of(2026, 12, 2, 5, 0));
    setDetectedAt(old, LocalDateTime.of(2026, 11, 1, 6, 0));
    entityManager.clear();

    var page = topicRepository.search(
        Platform.REDDIT, "DevTools", LocalDateTime.of(2026, 12, 1, 0, 0),
        PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "trendScore")
            .and(Sort.by(Sort.Direction.DESC, "id"))));

    assertThat(page.getContent()).extracting(TrendTopic::getTopic).containsExactly("reddit");
    assertThat(page.getTotalElements()).isEqualTo(1);
}

@Test
void trendSearchShowsNullPlatformOnlyWithoutFilter() {
    TrendTopic unknown = topicRepository.saveAndFlush(trend("unknown", null, "Other", 0.5));
    entityManager.clear();

    var unfiltered = topicRepository.search(
        null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));
    var filtered = topicRepository.search(
        Platform.REDDIT, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));

    assertThat(unfiltered.getContent()).extracting(TrendTopic::getId).contains(unknown.getId());
    assertThat(filtered.getContent()).isEmpty();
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

    var first = postRepository.search(
        Platform.REDDIT, LocalDateTime.of(2026, 1, 1, 12, 0),
        PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "scrapedAt")
            .and(Sort.by(Sort.Direction.DESC, "id"))));

    assertThat(first.getContent()).extracting(ScrapedPost::getExternalId).containsExactly("b");
    assertThat(first.getTotalElements()).isEqualTo(1);
    assertThat(first.getTotalPages()).isEqualTo(1);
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
        .extracting(ScrapedPostRepository.PlatformLastScraped::getPlatform,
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
        .extracting(ScrapedPost::getExternalId)
        .containsExactly("shared", "shared");
}
```

Add these helpers:

```java
private TrendTopic trend(String topic, Platform platform, String category, double score) {
    return TrendTopic.builder()
        .topic(topic).primaryPlatform(platform).category(category)
        .trendScore(score).mentionCount(2)
        .build();
}

private void setDetectedAt(TrendTopic topic, LocalDateTime detectedAt) {
    entityManager.createQuery(
            "update TrendTopic t set t.detectedAt = :detectedAt where t.id = :id")
        .setParameter("detectedAt", detectedAt)
        .setParameter("id", topic.getId())
        .executeUpdate();
}
```

Add the imports `org.springframework.data.domain.PageRequest`, `org.springframework.data.domain.Sort`, and `static org.assertj.core.api.Assertions.tuple`.

- [ ] **Step 2: Run the integration tests**

Start Docker Desktop first.
Run: `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`

Expected: `BUILD SUCCESS` when the queries from Tasks 3 through 5 are correct.
If a test fails, the failure names the query to fix in Step 3.

- [ ] **Step 3: Fix any Postgres-only query problems**

Keep the JPQL from Tasks 3 and 5.
If Postgres rejects a nullable typed parameter, keep the same method signature and add an explicit cast in the JPQL rather than splitting the query into several methods.
Do not change the H2 path.

- [ ] **Step 4: Run the integration tests to verify they pass**

Run: `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java
# Also stage any files changed in Step 3.
git add -u -- src/main/java/com/aziz0519/aiagent/repository/
git commit -m "test: cover paged and filtered repositories on Postgres"
```

---

### Task 10: End-to-end API integration test

**Files:**
- Create: `src/test/java/com/aziz0519/aiagent/integration/TrendApiIT.java`

**Interfaces:**
- Consumes: all HTTP endpoints from Tasks 2 through 6.
- Produces: a Postgres-backed MockMvc test that proves stats, paged trends, and detail together.

- [ ] **Step 1: Write the failing test**

`TrendApiIT`:

```java
package com.aziz0519.aiagent.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@Transactional
class TrendApiIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired MockMvc mockMvc;
    @Autowired ScrapedPostRepository postRepository;
    @Autowired TrendTopicRepository topicRepository;
    @Autowired TrendAnalysisRepository analysisRepository;
    @Autowired EntityManager entityManager;

    @Test
    void servesStatsPagedTrendsAndResolvedDetail() throws Exception {
        ScrapedPost reddit = postRepository.saveAndFlush(post("1abc23", Platform.REDDIT, 312));
        postRepository.saveAndFlush(post("2def45", Platform.HACKERNEWS, 90));
        TrendAnalysis analysis = analysisRepository.saveAndFlush(TrendAnalysis.builder()
            .rawAnalysis("raw").platform(Platform.REDDIT).postsAnalysis(2).build());
        TrendTopic trend = topicRepository.saveAndFlush(TrendTopic.builder()
            .topic("AI code review").summary("summary").reasoning("reasoning")
            .category("DevTools").mentionCount(2).trendScore(0.92)
            .primaryPlatform(Platform.REDDIT).samplePostIds("1abc23")
            .analysis(analysis).build());
        entityManager.clear();

        mockMvc.perform(get("/api/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalPosts").value(2))
            .andExpect(jsonPath("$.postsByPlatform.REDDIT").value(1))
            .andExpect(jsonPath("$.activeTrends").value(1));

        mockMvc.perform(get("/api/trends").param("platform", "REDDIT").param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(trend.getId()))
            .andExpect(jsonPath("$.content[0].signalPercent").value(92))
            .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/trends/{id}", trend.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reasoning").value("reasoning"))
            .andExpect(jsonPath("$.relatedPosts[0].id").value(reddit.getId()))
            .andExpect(jsonPath("$.relatedPosts[0].externalId").value("1abc23"))
            .andExpect(jsonPath("$.unresolvedRelatedIds").isEmpty());

        mockMvc.perform(get("/api/posts").param("platform", "HACKERNEWS"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].externalId").value("2def45"))
            .andExpect(jsonPath("$.content[0].content")).doesNotExist();
    }

    private ScrapedPost post(String externalId, Platform platform, int score) {
        return ScrapedPost.builder()
            .externalId(externalId).platform(platform).title("title-" + externalId)
            .content("content-" + externalId).url("https://example.com/" + externalId)
            .author("author").score(score).commentCount(4).subReddit("java")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 0))
            .build();
    }
}
```

- [ ] **Step 2: Run the test**

Run: `.\mvnw.cmd "-Dit.test=TrendApiIT" verify`

Expected: `BUILD SUCCESS` when every route from Tasks 2 through 6 is wired correctly.
If a route or mapping is missing, the failure names it for Step 3.

- [ ] **Step 3: Fix any serialization or transaction problems**

Keep DTO construction inside the service transaction.
Do not add `open-in-view: true` or `@JsonIgnore` to entities.
If a lazy association is touched in the controller, move that access into the service that already maps the DTO.

- [ ] **Step 4: Run the test to verify it passes**

Run: `.\mvnw.cmd "-Dit.test=TrendApiIT" verify`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/test/java/com/aziz0519/aiagent/integration/TrendApiIT.java
git commit -m "test: verify the dashboard API end to end on Postgres"
```

---

### Task 11: Update repository documentation

**Files:**
- Modify: `AGENTS.md`

**Interfaces:**
- Consumes: the final endpoint list and defaults from Tasks 2 through 6.
- Produces: documentation that matches the shipped contract.

- [ ] **Step 1: Update the API section**

Replace the current API and UI constraints bullets about entity responses with a section that states:

- `GET /api/stats` returns `StatsResponse`.
- `GET /api/trends` returns `PageResponse<TrendSummary>` and accepts `page`, `size`, `platform`, `category`, `since`, `sort`, and `direction`.
- `GET /api/trends/{id}` returns `TrendDetail` with `relatedPosts` and `unresolvedRelatedIds`.
- `GET /api/posts` returns `PageResponse<PostSummary>` and accepts `page`, `size`, `platform`, `since`, `sort`, and `direction`.
- `POST /api/scrape/run` returns `RunCycleResponse`, and `POST /api/scrape/platform/{platform}` returns `List<PostSummary>`.
- `GET /api/trends/latest`, `GET /api/trends/category/{category}`, `GET /api/trends/platform/{platform}`, `GET /api/trends/stats`, and `GET /api/scrape/posts` are gone.
- DTOs live in `com.aziz0519.aiagent.dto`, mappers in `com.aziz0519.aiagent.mapper`, and entities are never serialized.
- Paging defaults to `page=0` and `size=20`, rejects negative pages, and clamps size to `1..100`.
- Time filters are `all`, `24h`, and `7d`.
- Errors use the `ApiError` shape with `timestamp`, `status`, `error`, `message`, and `path`.
- `spring.jpa.open-in-view` is `false`, so mapping happens inside transactional services.
- The LLM prompt includes `id=<externalId>` per post and the system prompt requires `relatedPostIds` to be copied from those ids.

Update the `TrendTopic.samplePostIds` gotcha to say Phase 3 resolves ids against `scraped_posts.external_id` and Phase 5 will replace the string with a relation.

- [ ] **Step 2: Update the phase list**

Change the Phase 3 line to `Phase 3 is done: DTOs, pagination, filtering, and trend detail.`

- [ ] **Step 3: Check the Markdown rules**

Confirm every sentence is on its own line and the file contains no em dash.

- [ ] **Step 4: Commit**

```bash
git add AGENTS.md
git commit -m "docs: document the phase 3 API contract"
```

---

### Task 12: Final verification

**Files:**
- No planned file changes.

**Interfaces:**
- Consumes: the whole branch.
- Produces: a verified build and integration suite.

- [ ] **Step 1: Confirm the Docker-free suite**

Run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`, all Surefire tests pass, no Docker required.

- [ ] **Step 2: Confirm the integration suite**

Start Docker Desktop if it is not running.
Run: `.\mvnw.cmd verify`

Expected: `BUILD SUCCESS`, all Surefire and Failsafe tests pass.

- [ ] **Step 3: Check the branch state**

Run: `git status --short`

Expected: no uncommitted changes.

Run: `git log --oneline -12`

Expected: one commit per task in this plan.

- [ ] **Step 4: Report the evidence**

Report the exact test counts from both runs, the final commit list, and any deferred issue.
Do not claim completion without the `BUILD SUCCESS` lines.
