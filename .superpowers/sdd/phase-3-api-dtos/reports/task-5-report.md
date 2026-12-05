# Task 5 Report: Posts list endpoint

## What I implemented

- Added `QueryParams.PostSort` with `SCRAPED_AT` (`scrapedAt`), `SCORE` (`score`), and `POSTED_AT` (`postedAt`), plus `QueryParams.postSort` and `QueryParams.postPageable(int, int, String, String)`.
- `postPageable` defaults to `scrapedAt` descending and always appends an `id` descending tie-break.
- Added `ScrapedPostRepository.search(Platform, LocalDateTime, Pageable)` with the exact JPQL from the brief.
- Removed `findByPlatformOrderByScrapedAtDesc` and `findTop200ByOrderByScrapedAtDesc`; kept `findAllByScrapedAtAfterOrderByScoreDesc` and `findByExternalIdIn`.
- Added `PostService.listPosts(Platform, Since, Pageable)` as `@Transactional(readOnly = true)`, using `since.cutoff(clock)` and `PageResponse.from(page.map(PostMapper::toSummary))`.
- Added `PostController` at `GET /api/posts`.
- Used `String` request params like `TrendController`, parsing them through `QueryParams.page/size/platform/since` so non-numeric and negative values return named 400s.
- Removed the old `@GetMapping("/posts")` from `ScrapeController` and its now-unused imports.
- Replaced the removed derived-query assertions in `PostgresRepositoryIT` with `search` calls, including the null-filter, platform-filter, and cutoff-filter cases.

## What I tested and test results

Focused suite:

```
.\mvnw.cmd "-Dtest=PostServiceTest,PostControllerTest" test
```

Result: 14/14 passing (`PostControllerTest` 13, `PostServiceTest` 1), `BUILD SUCCESS`.

Full Docker-free suite:

```
.\mvnw.cmd test
```

Result: 55/55 passing, `BUILD SUCCESS`.
The only warning is the pre-existing `LlmAnalysisServiceTest` 429 retry log and Mockito's self-attaching notice; neither is introduced by this task.

## TDD Evidence

### RED

After adding the tests but before implementation:

```
.\mvnw.cmd "-Dtest=PostServiceTest,PostControllerTest" test
```

Output included:

```
PostControllerTest.java:[27,36] cannot find symbol
  symbol:   class PostService
  location: package com.aziz0519.aiagent.service
PostControllerTest.java:[29,13] cannot find symbol
  symbol: class PostController
PostServiceTest.java:[38,5] cannot find symbol
  symbol:   class PostService
```

Expected failure: the production classes and repository method did not exist yet.

### GREEN

After implementation:

```
.\mvnw.cmd "-Dtest=PostServiceTest,PostControllerTest" test
Tests run: 13 ... PostControllerTest
Tests run: 1 ... PostServiceTest
Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Then the full suite:

```
.\mvnw.cmd test
Tests run: 55, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Files changed

- `src/main/java/com/aziz0519/aiagent/service/PostService.java` (new)
- `src/main/java/com/aziz0519/aiagent/controller/PostController.java` (new)
- `src/main/java/com/aziz0519/aiagent/query/QueryParams.java`
- `src/main/java/com/aziz0519/aiagent/repository/ScrapedPostRepository.java`
- `src/main/java/com/aziz0519/aiagent/controller/ScrapeController.java`
- `src/test/java/com/aziz0519/aiagent/service/PostServiceTest.java` (new)
- `src/test/java/com/aziz0519/aiagent/controller/PostControllerTest.java` (new)
- `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`

## Self-review findings

- Covered all post sorts (`scrapedAt`, `score`, `postedAt`) and the `id` descending tie-break.
- Added the same invalid-parameter and size/page clamping coverage that `TrendControllerTest` has, so the post endpoint's rules are verified end to end through MVC.
- The `PostControllerTest` calls verify `PostService` receives the parsed `Platform` and `Since` values and the expected `Pageable`.
- No JPA entity leaks from `/api/posts`; it returns `PageResponse<PostSummary>`.
- No new tables, columns, indexes, or Flyway migrations.

## Issues or concerns

- Docker was not running (`docker version` failed with the named-pipe error), so I could not execute `.\mvnw.cmd verify` to run `PostgresRepositoryIT` against `postgres:17-alpine`.
  The IT was updated and compiles during `.\mvnw.cmd test`, and its `search` JPQL mirrors the already-shipped `TrendTopicRepository.search` null-filter pattern.
  The Postgres-backed assertion should be confirmed in CI.

## Fix round 1: type Postgres nullable date parameters

### What changed

- `ScrapedPostRepository.search`: the null-check occurrence now casts the timestamp so Postgres can infer the placeholder type:
  `and (cast(:scrapedAfter as LocalDateTime) is null or p.scrapedAt >= :scrapedAfter)`.
- `TrendTopicRepository.search`: same fix applied to the latent defect in the trend query.
  The parameter was renamed to `detectedAfter` with `@Param("detectedAfter")` so the JPQL and method signature agree:
  `AND (cast(:detectedAfter as LocalDateTime) IS NULL OR t.detectedAt >= :detectedAfter)`.
- Platform and category predicates were left untouched.
- `PostgresRepositoryIT` gained `trendSearchReturnsFilteredRows`, covering an unfiltered search, a platform filter, a category filter, and a non-null `detectedAfter` cutoff.
  `detectedAt` is set explicitly on the managed entities after save, the persistence context is flushed and cleared, and the query uses `Sort.by(DESC, "detectedAt").and(Sort.by(DESC, "id"))`.
- The existing post search assertions were kept and still pass.

### Covering tests and exact commands

Focused integration class, with Docker running (29.5.2):

```
.\mvnw.cmd -B "-Dit.test=PostgresRepositoryIT" verify
```

Relevant output:

```
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 27.72 s -- in com.aziz0519.aiagent.integration.PostgresRepositoryIT
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Full CI-equivalent:

```
.\mvnw.cmd -B verify
```

Relevant output:

```
[INFO] Tests run: 55, Failures: 0, Errors: 0, Skipped: 0
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in FlywayMigrationIT
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in PostgresContextIT
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in PostgresRepositoryIT
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

The only new warning in the IT run is the existing expected duplicate-key warning from `duplicateExternalIdOnSamePlatformIsRejected`.
The pre-existing `LlmAnalysisServiceTest` 429 retry log and Mockito self-attaching notice also remain and are not new.

### Commit

`ccbde94` fix: type Postgres nullable date parameters

### Remaining concerns

None. The earlier Docker availability concern is resolved; both the focused IT and the full `verify` run executed against `postgres:17-alpine` and passed.
