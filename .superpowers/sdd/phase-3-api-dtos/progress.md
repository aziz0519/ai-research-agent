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