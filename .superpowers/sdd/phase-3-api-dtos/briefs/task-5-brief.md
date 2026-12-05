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
