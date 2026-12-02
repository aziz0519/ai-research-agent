# Phase 3: DTOs, Pagination, and Filtering

**Date:** 2026-12-02
**Status:** Draft for approval

## Intent

Give the Phase 4 dashboard a stable, bounded HTTP contract instead of serialized JPA entities.

Today `/api/trends` and `/api/scrape` return entities directly.
With `open-in-view` enabled, Jackson walks the lazy `TrendTopic.analysis` association and serializes the whole `rawAnalysis` TEXT for every trend in a list.
`ScrapedPost.content` TEXT is exposed on every post, `/api/scrape/posts` is hard-capped at 200 rows with no metadata, and `/api/trends/stats` returns an untyped `Map`.
None of that is safe to build a dashboard against.

Phase 3 replaces those responses with DTOs, adds page metadata and whitelisted filters, and adds a trend detail endpoint that the Trends page needs.

## The screens this serves

The Phase 4 wireframe:

- Left sidebar: Dashboard, Trends, Scrape status.
- Dashboard: posts scraped, active trends, "Run research cycle" button, per-platform post breakdown, top trends across all platforms with a horizontal signal bar.
- Trends: clicking a trend opens its summary, why it is trending, and its related posts.

## Goals

- Every `/api/**` response is a DTO record, never an entity.
- List endpoints accept `page` and `size`, return page metadata, and never return unbounded rows.
- Trends can be filtered by platform, category, and time window.
- Posts can be filtered by platform and time window.
- Stats expose per-platform counts, active trends, total trends, last analysis time, and last scrape time per platform.
- The trend detail response includes the summary, the reasoning, the signal percent, and resolved related posts.
- The LLM prompt carries post identifiers so `relatedPostIds` refer to posts that actually exist.
- `spring.jpa.open-in-view` becomes `false`, so lazy access outside a transaction fails loudly instead of silently growing the payload.

## Non-goals

- No new tables, columns, or indexes.
  `TrendTopic.samplePostIds` stays a comma-separated string; Phase 5 replaces it with a real relation.
- No free-text search.
- No composed dashboard endpoint; the frontend calls stats and trends.
- No authentication, caching, or ETag support.
- No Angular work; that is Phase 4.
- No aggregation or history features; that is Phase 5.
- No database migration. The prompt change does not alter the schema.

## Anti-goals

- Shipping a response whose size depends on how much TEXT a row contains.
- Keeping the entity endpoints as aliases, which would leave two contracts to maintain.
- Making `.\mvnw.cmd test` require Docker.

## Constraints

- Java 17, Spring Boot 4.0.6, Spring Data JPA, H2 for unit and web tests, Postgres ITs under `verify`.
- The `test` profile must stay Docker-free and keep `create-drop`.
- `Platform` is an enum with `REDDIT`, `HACKERNEWS`, and `PRODUCTHUNT`.
- `TrendResponseParser` already rejects `trendScore` outside 0.0 to 1.0, so `signalPercent` is a straightforward conversion.
- JSON dates must be ISO-8601; the MVC layer uses Boot's Jackson defaults, not the Jackson 2 `ObjectMapper` bean in `JacksonConfig`, so a test must pin the format.

## Approaches

**A. One composed dashboard endpoint.** `GET /api/dashboard` returns stats plus top trends, next to `/api/trends`, `/api/trends/{id}`, and `/api/posts`.
Saves one request, but duplicates trend-list logic and needs its own tests for a response that changes whenever either half changes.

**B. Single-purpose resources, frontend composes.** `GET /api/stats`, `GET /api/trends`, `GET /api/trends/{id}`, `GET /api/posts`, plus the existing `POST /api/scrape/run`.
Every endpoint has one job and one test surface, and the dashboard calls stats and `trends?size=10`.

**C. Minimal change.** Keep existing routes, attach DTOs, page only the posts list.
Cheapest, but the detail view still needs a new route or a heavy list payload, and the entity leak stays.

**Chosen: B.**
It is the smallest API that serves the wireframe, keeps each response bounded, and gives Phase 4 a contract that does not change when the dashboard layout changes.

## API design

All responses are JSON with camelCase fields.
All timestamps are ISO-8601 local date-times, for example `2026-12-02T08:00:00`.

### `GET /api/stats`

Returns `StatsResponse`:

```json
{
  "totalPosts": 1284,
  "postsByPlatform": { "REDDIT": 980, "HACKERNEWS": 210, "PRODUCTHUNT": 94 },
  "activeTrends": 23,
  "totalTrends": 210,
  "lastAnalysisAt": "2026-12-02T08:00:00",
  "lastScrapedAtByPlatform": { "REDDIT": "2026-12-02T07:59:12" }
}
```

- `postsByPlatform` always contains every `Platform` value, with `0` when there are no rows.
- `activeTrends` counts trends with `detectedAt` within the last 24 hours.
- `lastAnalysisAt` is `null` when no analysis exists; the current service returns `now` as a placeholder and that stops.
- `lastScrapedAtByPlatform` only contains platforms that have at least one post.

### `GET /api/trends`

Query parameters:

- `page` (default `0`, must be `>= 0`).
- `size` (default `20`, clamped to `1..100`).
- `platform` (optional, `REDDIT|HACKERNEWS|PRODUCTHUNT`, case-insensitive; anything else is `400`).
- `category` (optional, exact match on the LLM category string, for example `AI/ML`).
- `since` (optional, one of `all`, `24h`, `7d`; default `all`; anything else is `400`).
- `sort` (optional, one of `trendScore`, `detectedAt`, `mentionCount`; default `trendScore`).
- `direction` (optional, `asc` or `desc`; default `desc`).

Returns `PageResponse<TrendSummary>`:

```json
{
  "content": [
    {
      "id": 12,
      "topic": "AI code review tools",
      "summary": "Teams are adopting agents that review pull requests.",
      "category": "DevTools",
      "mentionCount": 14,
      "trendScore": 0.92,
      "signalPercent": 92,
      "primaryPlatform": "REDDIT",
      "detectedAt": "2026-12-02T06:00:00"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 23,
  "totalPages": 3
}
```

- `signalPercent` is `round(trendScore * 100)`, clamped to `0..100`.
- `primaryPlatform` is nullable, because `TrendResponseParser` stores `null` when the LLM returns a blank or unrecognized platform.
  A trend with no primary platform still appears in unfiltered lists and in the dashboard strip; it is excluded when `platform` is supplied, since the filter means "primary platform equals this value."
- Ties on the sort field break on `id` descending so paging is deterministic.
- The dashboard uses `?size=10` for the top trends strip.

### `GET /api/trends/{id}`

Returns `TrendDetail`, which is `TrendSummary` plus:

```json
{
  "reasoning": "Mention volume doubled across three subreddits in 24 hours.",
  "analysisId": 7,
  "relatedPosts": [
    {
      "id": 55,
      "externalId": "1abc23",
      "platform": "REDDIT",
      "title": "We replaced manual code review with an agent",
      "url": "https://reddit.com/r/programming/comments/1abc23",
      "author": "someone",
      "score": 312,
      "commentCount": 47,
      "subReddit": "programming",
      "postedAt": "2026-12-01T22:10:00",
      "scrapedAt": "2026-12-02T03:00:00"
    }
  ],
  "unresolvedRelatedIds": ["2def45"]
}
```

- Missing id returns `404` with the standard error body.
- `analysisId` is `null` when the trend has no analysis row.
- `relatedPosts` resolves `samplePostIds` against `scraped_posts.external_id`.
  Ids are deduplicated in stored order.
  When an external id matches rows on several platforms, the row matching the trend's `primaryPlatform` wins; otherwise the most recently scraped row wins.
  An id that matches nothing lands in `unresolvedRelatedIds` instead of being dropped silently.
- The detail response never includes `analysis.rawAnalysis`.

### `GET /api/posts`

Query parameters: `page`, `size` (same rules as trends), `platform`, `since`, `sort` (`scrapedAt`, `score`, `postedAt`; default `scrapedAt`), `direction` (default `desc`).

Returns `PageResponse<PostSummary>`:

```json
{
  "content": [
    {
      "id": 55,
      "platform": "REDDIT",
      "externalId": "1abc23",
      "title": "We replaced manual code review with an agent",
      "url": "https://reddit.com/r/programming/comments/1abc23",
      "author": "someone",
      "score": 312,
      "commentCount": 47,
      "subReddit": "programming",
      "contentPreview": "We tried an agent on 40 pull requests...",
      "postedAt": "2026-12-01T22:10:00",
      "scrapedAt": "2026-12-02T03:00:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1284,
  "totalPages": 65
}
```

- `contentPreview` is the first 280 characters of `content`, or `null`.
- `proxyIpUsed` and the full `content` are never exposed.
- Ties on the sort field break on `id` descending, the same rule as trends, so paging is deterministic.

### `POST /api/scrape/run`

Returns `RunCycleResponse` instead of a `Map`:

```json
{ "scrapeResults": { "REDDIT": 25 }, "analyzedPosts": 25, "analysisId": 12 }
```

- `analysisId` is `null`, not the string `"none"`, when no analysis ran.

### `POST /api/scrape/platform/{platform}`

Returns `List<PostSummary>` for the rows that scrape just produced.
The list is naturally bounded by the scraper configuration.

### Errors

A `@RestControllerAdvice` returns:

```json
{
  "timestamp": "2026-12-02T08:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid value 'foo' for parameter 'platform'",
  "path": "/api/trends"
}
```

- Invalid enum, `since`, `sort`, `direction`, negative `page`, or non-numeric values return `400` with the offending parameter named.
- Unknown trend id returns `404`.

### Removed endpoints

`GET /api/trends/latest`, `GET /api/trends/category/{category}`, and `GET /api/trends/platform/{platform}` are removed.
Their behavior is covered by filters on `GET /api/trends`.

`GET /api/trends/stats` is replaced by `GET /api/stats`, and `GET /api/scrape/posts` is replaced by `GET /api/posts`.
Keeping them as aliases would leave two contracts and two test surfaces for the same data, which the anti-goals rule out, and they return an untyped `Map` and entities today.

The Angular app is still the CLI placeholder, so nothing consumes any of these routes.
The PR description must state this so the breaking change is on the record.

## Implementation notes

- New `dto` package with records: `PageResponse<T>`, `TrendSummary`, `TrendDetail`, `RelatedPost`, `PostSummary`, `StatsResponse`, `RunCycleResponse`, `ApiError`.
- New mapper classes `TrendMapper` and `PostMapper` convert entities to records.
  Mapping happens inside transactional service methods.
- `TrendService` gains `searchTrends(...)` and `getTrendDetail(id)`; `getTopTrends`, `getLatestTrends`, `getTrendsByCategory`, and `getTrendsByPlatform` are replaced.
- `ScrapedPostRepository` gains a paged search query with nullable filters, `long countByPlatform(Platform)` (replacing the `Object` return), `findByExternalIdIn(Collection<String>)`, and a group-by projection for last scrape time per platform.
- Queries use explicit JPQL with nullable parameters (`:platform is null or ...`) rather than Specifications, because the filters are few and the query stays visible where it is used.
- `TrendController` and `ScrapeController` return DTOs and take validated query parameters.
  Sort keys are whitelisted in the controller and mapped to a `Pageable` explicitly, so an unknown property cannot surface as a `500`.
- `LlmAnalysisService.buildPrompt` includes each post's external id, for example `[REDDIT id=1abc23] (score: 312, comments: 47) Title`.
  The system prompt gains a rule: `relatedPostIds` must be copied from the `id=` field of the posts used.
- Existing rows keep bare external ids.
  Resolution tries the bare id, so a stored id that happens to be real still resolves.
  A new format is not introduced, so no data backfill is needed.
- `application.yml` sets `spring.jpa.open-in-view: false`.

## Testing

- `@WebMvcTest` slices per controller with mocked services verify JSON shape, paging metadata, enum and sort validation, `400` bodies, and `404` for a missing trend.
  A test asserts the ISO-8601 timestamp format so a Jackson configuration change cannot alter the contract silently.
- `TrendServiceTest` and `ScrapedPostServiceTest` (or equivalents) cover mapping, `signalPercent`, related-post resolution order and platform preference, and empty results.
- `LlmAnalysisServiceTest` gains an assertion that every prompt line carries `id=<externalId>`.
- `PostgresRepositoryIT` gains the paged and filtered queries plus the platform count and last-scrape grouping.
- A new `TrendApiIT` boots the full context against `postgres:17-alpine`, seeds posts and trends, and verifies stats, a filtered paged list, and a detail response with resolved related posts through MockMvc.
- `.\mvnw.cmd test` stays Docker-free; the new IT runs only under `verify`.

## Risks

- JPQL nullable-parameter queries behave differently on H2 and Postgres for typed nulls; the Postgres IT covers the production dialect and the H2 tests cover the fast path.
- Removing existing endpoints is only safe because no consumer exists; the PR description must say so.
- `open-in-view: false` can expose a hidden lazy access in the existing code.
  Scraping and analysis map to DTOs or return DTOs after the change, and the IT suite will show any remaining case.
- Old rows can contain hallucinated ids, so `unresolvedRelatedIds` may be non-empty for trends detected before this phase.
  The UI should ignore that field or show it only in a debug view.

## Documentation

`AGENTS.md` gains an API section: the endpoint list, DTO rules, paging defaults and limits, filter values, error shape, and the note that entities are never serialized.
The Phase 3 line moves to done once the branch merges.

## Left to the builder

- Package placement of mappers and DTOs.
- Exact JPQL text and whether a projection interface or a record projection is used for the stats grouping.
- Whether `PageResponse` also exposes `sort` and `first`/`last` flags.
- Splitting tests between slice, service, and IT classes.
