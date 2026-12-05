# SDD ledger - plan: docs/superpowers/plans/2026-12-02-phase-3-api-dtos.md

fbe9fe618e23fb9cca6e806265bdb68043c0f361

## Pre-flight scan - task conflict matrix

| Task pair | Shared file / interface | What one produces vs what the other consumes | Ruling |
|---|---|---|---|
| Tasks 2,3 | TrendController, TrendService, TrendTopicRepository | Task 2 removes /stats, Task 3 replaces list method; Task 2 adds getStats, Task 3 adds searchTrends | Sequential, no contradiction |
| Tasks 2,3 | TrendTopicRepository | Task 2 adds countByDetectedAtAfter, Task 3 replaces derived queries with search | Sequential additions |
| Tasks 2,3,4,5 | ScrapedPostRepository | Task 2 adds countByPlatform (long) + grouping; Task 3 adds search; Task 4 adds findByExternalIdIn; Task 5 adds search + removes old methods | Sequential additions/removals |
| Tasks 3,4 | GlobalExceptionHandler | Task 3 creates it (BadRequest + type mismatch); Task 4 adds ResourceNotFoundException 404 handler | Sequential modification |
| Tasks 3,4 | TrendController | Task 3 creates list endpoint; Task 4 adds /{id} detail | Sequential |
| Tasks 5,6 | ScrapeController | Task 5 removes /posts handler; Task 6 types run and platform/{platform} responses | Sequential |
| Task 1 -> all | DTO records | All later tasks consume TrendSummary, TrendDetail, PostSummary, StatsResponse, RunCycleResponse, PageResponse | Task 1 must complete first |

No task contradicts the Global Constraints. The spec is the binding authority. Proceeding with Task 1.

Task 1: complete (commits d06a210, review clean - 9 tests passed)
Task 2: complete (commits 867aed6, review clean - all tests passed)
Task 3: complete (review clean - 11 tests passed)
Task 4: complete (review clean - all tests passed)
Ruling: Interpreted 'phase 5' as Task 5 (posts list endpoint) in the active Phase 3 plan because the ledger and plan show Tasks 1-4 complete and no separate Phase 5 plan exists. - Keeps execution on the approved plan. - Cost if wrong: small context mismatch; user can redirect.
Task 5: CI (`.\mvnw.cmd -B verify`) failed - `PostgresRepositoryIT.derivedQueriesReturnExpectedRows`: "could not determine data type of parameter $3".
Root cause: Hibernate expands a named parameter into separate JDBC placeholders per occurrence; the placeholder used only in `:param is null` is untyped, and Postgres rejects an untyped `LocalDateTime` null.
Ruling: the spec mandates explicit JPQL (not Specifications), so keep JPQL and cast the timestamp parameter on the null-check occurrence: `cast(:scrapedAfter as LocalDateTime) is null` and `cast(:detectedAfter as LocalDateTime) is null`.
The trend search has the same latent defect and is not exercised against Postgres, so fix both repositories and add Postgres IT coverage for trend search with null filters.
Verified the cast fix locally against `postgres:17-alpine` before dispatching.
Task 5: fix round 1/5 (1 addressed, 0 open - Postgres typed null parameter; commits 5d04fbd..ccbde94).
Task 5: complete (commits 96589f7..ccbde94, review clean).
Integration: remote `origin/feature/phase-3-api-dtos` gained CodeRabbit commit `b676cb2` (already merged to main via PR #20) that overlaps the trend repository and IT.
Rebased Task 5 onto `b676cb2` and combined both fixes: kept CodeRabbit's removal of the hardcoded `ORDER BY` (pageable sorting), kept the typed-null cast, and kept both trend IT tests.
Rebased SHAs: `5633552` (posts list), `a044754` (typed null fix); pushed as `b676cb2..a044754`.
Post-rebase `.\mvnw.cmd -B verify`: 56 unit + 11 integration tests, BUILD SUCCESS.
Task 6: dispatch (base a044754; stale plan note: Task 5 already removed /api/scrape/posts, so Task 6 only types the remaining responses).
Task 6: complete (commit 9cbb97c, review clean - 60 tests passed).
Task 6: minor (deferred): `ScrapeControllerTest.platformScrapeReturnsPostSummaries` asserts only fields the entity also exposes; add a negative assertion that entity-only fields are absent. Point the final whole-branch review at this.
Task 7: already satisfied by CodeRabbit commit `b676cb2` (merged to main via PR #20) - prompt now includes `id=` markers and the relatedPostIds rule; `LlmAnalysisServiceTest` 7/7 pass. No separate commit needed.
Task 8: dispatch (base 9cbb97c; add `spring.jpa.open-in-view: false` plus an Environment assertion).
Task 8: complete (commit 331bf54, review clean).
Task 9: complete (commit 57bc533; PostgresRepositoryIT has 11 tests, including null-platform trend search, `findLastScrapedAtByPlatform`, `findByExternalIdIn`, and post pagination totals/second page).
Task 10: complete (commit 1ca7451; TrendApiIT 1/1, BUILD SUCCESS).
Task 11: complete (commit 2c5af75; AGENTS.md documents the DTO contract, removed routes, paging defaults, and Phase 3 done).
Task 12: Docker-free `.\mvnw.cmd -B test` = 61 tests, 0 failures, exit 0, BUILD SUCCESS.
Task 12: `.\mvnw.cmd -B verify` = 61 Surefire + 16 Failsafe (FlywayMigrationIT 2, PostgresContextIT 2, PostgresRepositoryIT 11, TrendApiIT 1), 0 failures, exit 0, BUILD SUCCESS.
Task 12: acceptance spot checks pass: `open-in-view: false`, LLM prompt has `id=<externalId>` plus `relatedPostIds` rule, no controller returns an entity, no em dash in AGENTS.md or Java sources.
Task 5: minor (deferred): `PostControllerTest` invalid-parameter tests assert `message` but only the invalid-platform test asserts the full error shape (`status`, `path`); make error-shape assertions consistent. Point the final whole-branch review at this.
