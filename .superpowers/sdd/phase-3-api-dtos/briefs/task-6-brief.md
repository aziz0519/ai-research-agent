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

