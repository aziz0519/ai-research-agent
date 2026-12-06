# SDD ledger - plan: docs/superpowers/plans/2026-12-05-phase-4-angular-dashboard.md

Plan: `docs/superpowers/plans/2026-12-05-phase-4-angular-dashboard.md`
Spec: `docs/superpowers/specs/2026-12-05-phase-4-angular-dashboard-design.md`
Design system: `design-system/ai-research-agent/MASTER.md`
Branch: `feature/phase-4-angular-dashboard`
Merge base: `1f8d8d0`
Plan amendment commit: `9ac29ac` (pins fixture and copy contracts found in preflight)

## Pre-flight scan

Scan run before Task 1 against the plan as amended at `9ac29ac`.

| Tasks | Produces -> Consumes | Finding | Ruling |
|---|---|---|---|
| T1 -> T2 | `Platform` -> `Platform` | Clean. | None. |
| T1 -> T3 | `Platform`, DTOs -> `PlatformBadge` inputs | Clean. `primaryPlatform` is nullable per spec. | R9: follow the spec's nullable `primaryPlatform`; do not widen `id`. |
| T1 -> T5 | `ApiService.runCycle`, `RunCycleResponse`, `ApiRequestError`, `errorMessage` -> service and panel | `runCycleFixture` was written as "returns", but tests use it as a value; exact fixture copy was not pinned. | R1/R8: `runCycleFixture`, `statsFixture`, `trendDetailFixture`, and `postFixture` are constants; reasoning contains `The reasoning`; post title is `Fixture post`. Plan amended. |
| T1 -> T6 | `StatsResponse` maps, `TrendSummary` -> dashboard rows | Missing map keys and null timestamps are handled by `?? 0` and formatters. | None. |
| T1 -> T7 | `TrendQuery`, `PageResponse` -> trends state | `since: all` is omitted; test object uses `since: undefined`, which `toHaveBeenCalledWith` treats as absent. | None. |
| T1 -> T8 | `TrendDetail`, `RelatedPost` -> detail page | `unresolvedRelatedIds` is modeled but must not render. Exact empty copy was unpinned. | R6: model the field, render nothing, and use the exact spec copy. Plan amended. |
| T1 -> T9 | `PostSummary`, `StatsResponse`, `RunCycleResponse` -> scrape page | Fixture title and empty copy were unpinned. | R1/R7: fixture title `Fixture post`; empty title `No posts have been scraped yet`. Plan amended. |
| T2 -> T3 | `formatPlatform` -> badge label | Clean. | None. |
| T2 -> T6/T7/T8/T9 | `formatNumber`, `formatDateTime`, `formatRelativeTime`, `formatPercent`, `formatPlatform` -> pages | Formatter names are consistent across tasks. | None. |
| T3 -> T4 | `Icon` input API -> page-header, pagination, states | Clean. | None. |
| T3 -> T5 | `Icon` play -> run-cycle button | Clean. | None. |
| T3 -> T6/T7/T8/T9 | `PlatformBadge`, `SignalBar`, `StatTile` -> pages | Dashboard and detail selectors needed class names; they were unpinned. | R4/R6: `platform-bar`, `trend-list`, `related-post` classes pinned. Plan amended. |
| T4 -> T5 | `ErrorState` -> run-cycle panel? | Run-cycle panel renders its own alert; it does not consume `ErrorState`. No conflict. | None. |
| T4 -> T6/T7/T9 | `PageHeader`, `Pagination`, `EmptyState`, `ErrorState` -> pages | Input and output names are consistent. | None. |
| T5 -> T6 | `RunCycleService.completed` -> dashboard refresh; panel success copy | Dashboard test expects `Research cycle complete`; panel copy was unpinned. | R3: success title `Research cycle complete`; live line includes `Scraping and analyzing. This can take a minute.`. Plan amended. |
| T5 -> T9 | `RunCycleService.completed` -> scrape refresh | Both stats and posts refresh; test expects two calls each. | None. |
| T6 -> T10 | `DashboardPage` -> lazy route | Clean. | None. |
| T7 -> T10 | `TrendsPage` -> lazy route | Clean. | None. |
| T8 -> T10 | `TrendDetailPage` -> lazy route | Clean. | None. |
| T9 -> T10 | `ScrapePage` -> lazy route | Clean. | None. |
| T7/T8/T9 -> tests | `ActivatedRoute` stub -> route-driven state | Tests emit before component creation, but the plan did not specify a replaying subject. | R2: use `BehaviorSubject<ParamMap>` seeded with an empty map (detail seeded with `id: '1'`) in route stubs. Plan amended. |
| T10 -> all pages | `appConfig` HTTP providers, interceptor, styles -> pages | All pages use relative `/api`; interceptor is the only error normalizer. | None. |

| Task | Self-consistency check | Finding | Ruling |
|---|---|---|---|
| T1 | Types, query helpers, interceptor, service, and fixtures against their tests | Fixture constants and exact copy were ambiguous. | R1/R8: plan amended to pin constants and copy. |
| T2 | Formatter tests against formatter descriptions | Clean. Future timestamps return `now`; invalid returns `Unknown`. | None. |
| T3 | Icon geometry, badge tone, bar clamp, stat tile tests | Clean. Dashboard icon needs 4 `rect` elements per Lucide. | None. |
| T4 | Pagination range, buttons, empty result, state components | Empty result needs `0 of 0` and `Page 1 of 1`; implementation must special-case total 0. | None. |
| T5 | Service signals, double-start, interval, panel result and error | Success title and live copy were unpinned. | R3: plan amended. |
| T6 | Loaders, computed rows, template classes, refresh test | Panel headings and classes were unpinned. | R4: plan amended. |
| T7 | Route state, filter navigation, pagination, keep-busy test | Replay subject and previous-data retention were implicit. | R2/R5: plan amended. |
| T8 | Detail loading, invalid id, 404, related posts | Replay subject and item class were implicit. | R2/R6: plan amended. |
| T9 | Stats load, posts load, filter navigation, run refresh | "Load stats and posts on every emission" caused needless stats calls and was not required by the spec. | R7: load stats once on init, load posts per query emission, refresh both after a run. Plan amended. |
| T10 | Shell tests, routes, providers, tokens, fonts, proxy | Six font CSS entries match three weights across two families; powershell/browser manual steps are verification only. | None. |
| T11 | Seed SQL against `V1__baseline.sql`, README, gates | Seed columns match the baseline; `signalPercent` is derived and not stored. | None. |

### Rulings

- R1: Pin fixture values and cross-task substrings in Task 1 - later tests assert them - cost if wrong: a fixture edit and one re-run.
- R2: Use `BehaviorSubject<ParamMap>` in route stubs - tests emit before creation - cost if wrong: one test-helper edit.
- R3: Pin run-cycle success and live copy - dashboard and panel tests assert them - cost if wrong: one copy edit.
- R4: Pin dashboard panel headings and selector classes - tests query them - cost if wrong: one template edit.
- R5: Keep previous rows during a trends page/filter load - design says refreshing keeps data visible - cost if wrong: a dim/retain tweak.
- R6: Pin detail related-post class and empty message - tests query them - cost if wrong: one template edit.
- R7: Load scrape stats once, posts per query emission - spec makes stats independent of platform/page - cost if wrong: one extra stats request after pagination.
- R8: `runCycleFixture` is a constant - tests pass it as a value - cost if wrong: a fixture signature edit.
- R9: `TrendSummary.primaryPlatform` is `Platform | null` per spec - Java and schema allow null - cost if wrong: a badge null-guard already exists.
- R10: Accept the per-page latest-only request counter as small state-machine repetition - page state shapes differ and a shared helper would couple them - cost if wrong: extract a helper in the fix loop.
- R11: Keep `postsByPlatform` as `Record<Platform, number>` per spec - backend fills all keys - cost if wrong: change to `Partial` and keep the existing `?? 0` guards.
- R12: Task 9 test call counts still hold with stats loaded once: initial getStats 1, after run 2.

## Progress

Task 1: complete (commits 9ac29ac..0355f2c, review clean, 2 minor deferred).
- Deferred minor: explicit Vitest imports in interceptor spec differ from global style.
- Deferred minor: several new files begin with a UTF-8 BOM; normalize at final cleanup if repo is BOM-less.
- Task 1 build gate: `npm run build` passed at `0355f2c` (controller-run because the implementer reported before running it).

Task 2: complete (commits 0355f2c..04ad3ca, review clean, 4 minor deferred).
- Deferred minor: add `formatPlatform(undefined)` and future-relative-time tests; add exact 60-minute and 24-hour boundary assertions; report line counts were inaccurate.
- Task 2 build gate: `npm run build` passed at `04ad3ca`.

Task 3: complete (commits 04ad3ca..08c15b1, tests: npm test -- --watch=false -> 40 passed).

Task 4: complete (commits 08c15b1..980821f, tests: npm test -- --watch=false -> 40 passed).

Task 5: complete (commits 980821f..c734363, tests: npm test -- --watch=false -> 40 passed).

Task 6: complete (commits c734363..e7f6481, tests: npm test -- --watch=false -> 46 passed).

Task 7: complete (commits e7f6481..56d3b95, tests: npm test -- --watch=false -> 55 passed).

Task 8: complete (commit ffcf67e, tests: npm test -- --watch=false -> 76 passed).
- Deferred minor: the route test stubs use a seeded `BehaviorSubject<ParamMap>` per R2.

Task 9: complete (commit ffcf67e, tests: npm test -- --watch=false -> 76 passed).
- Deferred minor: error status is captured per request so the error state can show the HTTP code.

Task 10: complete (commit a8a7e4c, rebased onto f4d97bf, tests: npm test -- --watch=false -> 88 passed, build clean with no budget warnings).
- The remote CodeRabbit commit f4d97bf rewrote `scrape.page.css` against the template classes (`.panel`, `.platform-card`, `.post-table`), so the rebase kept that version instead of the equivalent local rewrite.
- The auto-merge of `app.routes.ts` produced a duplicate `trends` route; 68c8498 removes it so the six-route test still holds.
- Dev server booted and `/api/stats` was proxied to `localhost:8080` (ECONNREFUSED with no backend), which confirms the proxy path.

Task 11: complete (commit c0bd61a, tests: npm test -- --watch=false -> 88 passed, build clean).
- Seed SQL matches the `V1__baseline.sql` columns and reseeds the identity sequences.
- README now documents the backend, the frontend workflow, the `:4200` proxy, the gates, and the seed data.
- Skipped: the browser pass and run-cycle check need a running Postgres and a real `OPENAI_API_KEY`, and neither is available in this environment.
  Component tests cover the loading, empty, error, and not-found states instead.
