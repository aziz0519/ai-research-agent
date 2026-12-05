# Phase 4 Angular Operator Dashboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Angular 21 placeholder with a dark operator console that shows research stats, trends, trend evidence, and scrape health against the existing Phase 3 API.

**Architecture:** A typed core API layer feeds standalone signal-based feature pages through a persistent sidebar shell.
Shared presentational components and one root run-cycle service carry the repeated table, state, and long-running-action behavior.
Styling is a handcrafted CSS token system with CSS bars, no UI framework and no chart library.

**Tech Stack:** Angular 21.2 standalone components, signals, built-in control flow, HttpClient with functional interceptors, Vitest 4 through the Angular unit-test builder, TypeScript 5.9, handcrafted CSS, `@fontsource` font assets.

**Spec:** `docs/superpowers/specs/2026-12-05-phase-4-angular-dashboard-design.md`

## Global Constraints

- Use Angular 21 standalone components, signals, `input()` and `output()`, and `@if`/`@for`/`@switch`.
- Do not add a UI component library, chart library, state management library, CSS framework, or date library.
- The only new packages are `@fontsource/fira-code` and `@fontsource/fira-sans` for self-hosted font assets.
- All browser API calls use relative `/api` URLs.
  Never hardcode `http://localhost:8080` in application code.
- Every list comes from the paged API.
  Do not render an unbounded collection or bypass `PageResponse`.
- The interface is dark-only and uses the tokens and values in the design doc.
- Do not use the em dash character anywhere in code, comments, tests, or copy.
- Every full Markdown sentence goes on its own line.
- External post links use `target="_blank"` and `rel="noopener noreferrer"`.
- Every icon-only control has an `aria-label`.
  Decorative icons use `aria-hidden="true"`.
- Every requested region that is waiting sets `aria-busy="true"`.
- Run-cycle progress and failures use a live region.
- Keep every component stylesheet under the 4kB warning budget.
- Run `npm test -- --watch=false` and `npm run build` before claiming a task is complete.
- Tests never call a real backend and never perform scraping or LLM work.
- Commit messages do not add an agent name as co-author.

## Review Focus

- Missing map keys in `StatsResponse.postsByPlatform`, `StatsResponse.lastScrapedAtByPlatform`, and `RunCycleResponse.scrapeResults` must render as 0 or "Never", never as blank, `NaN`, or a crash.
- Invalid or absent route query values such as `platform=garbage`, `page=-4`, `page=abc`, and `since=nope` must fall back to defaults without sending a broken request.
- Null, missing, or invalid API timestamps must render as "Never" where the design calls for it and "Unknown" otherwise, never as "Invalid Date".
- A second run-cycle click, or navigating away while a run is in flight, must not start a duplicate request or throw.
- A trend id that is not found or not a positive integer must render the dedicated not-found state, and an empty related-post list must render its empty message.

---

## File Structure

```text
src/app/
  app.ts, app.html, app.css, app.spec.ts       app shell and shell tests
  app.config.ts                                router, HttpClient, error interceptor
  app.routes.ts                                lazy feature routes and titles
  core/api/
    api.models.ts                              DTO types and query types
    query.ts                                   URL query parsing with safe defaults
    api-error.ts                               ApiRequestError and message helpers
    api-error.interceptor.ts                   HttpErrorResponse normalization
    api.service.ts                             the only HTTP entry point
    query.spec.ts
    api.service.spec.ts
    api-error.interceptor.spec.ts
  core/format/
    format.ts                                  numbers, dates, relative time, labels
    format.spec.ts
  shared/
    icon/icon.ts
    platform-badge/platform-badge.ts
    signal-bar/signal-bar.ts
    stat-tile/stat-tile.ts
    page-header/page-header.ts
    pagination/pagination.ts
    empty-state/empty-state.ts
    error-state/error-state.ts
    run-cycle/run-cycle.service.ts
    run-cycle-button/run-cycle-button.ts
    run-cycle-panel/run-cycle-panel.ts
  features/
    dashboard/dashboard.page.ts|html|css|spec.ts
    trends/trends.page.ts|html|css|spec.ts
    trends/trend-detail.page.ts|html|css|spec.ts
    scrape/scrape.page.ts|html|css|spec.ts
  testing/fixtures.ts                          typed sample API payloads
src/styles.css                                 tokens, base styles, shared classes
src/index.html                                 product title
proxy.conf.json                                /api development proxy
angular.json                                   fonts, proxy, serve config
```

Shared small components use inline templates so their behavior and markup stay together.
Feature pages use separate templates and stylesheets.

---

### Task 1: Typed API Layer and Error Handling

**Files:**
- Create: `src/app/core/api/api.models.ts`
- Create: `src/app/core/api/query.ts`
- Create: `src/app/core/api/api-error.ts`
- Create: `src/app/core/api/api-error.interceptor.ts`
- Create: `src/app/core/api/api.service.ts`
- Create: `src/app/testing/fixtures.ts`
- Test: `src/app/core/api/query.spec.ts`
- Test: `src/app/core/api/api.service.spec.ts`
- Test: `src/app/core/api/api-error.interceptor.spec.ts`

**Interfaces:**
- Consumes: the Phase 3 DTO JSON contract.
- Produces:
  - `PLATFORMS`, `Platform`, `Since`, `TrendSort`, `PostSort`, `Direction`.
  - `PageResponse<T>`, `TrendSummary`, `TrendDetail`, `RelatedPost`, `PostSummary`, `StatsResponse`, `RunCycleResponse`, `TrendQuery`, `PostQuery`.
  - `parsePlatform(value: string | null): Platform | undefined`.
  - `parseSince(value: string | null): Since`.
  - `parseTrendSort(value: string | null): TrendSort`.
  - `parsePostSort(value: string | null): PostSort`.
  - `parsePage(value: string | null): number`.
  - `ApiRequestError` with `status: number`, `message: string`, `path: string | null`.
  - `errorMessage(error: unknown, fallback?: string): string`.
  - `toRequestError(error: unknown): ApiRequestError`.
  - `apiErrorInterceptor(req, next): Observable<HttpEvent<unknown>>`.
  - `ApiService` with `getStats`, `getTrends`, `getTrend`, `getPosts`, and `runCycle`.
  - `src/app/testing/fixtures.ts` exports `statsFixture`, `trendSummary`, `trendDetailFixture`, `postFixture`, `pageResponse`, and `runCycleFixture`.

- [ ] **Step 1: Write the failing query parsing tests**

```ts
import { parsePage, parsePlatform, parsePostSort, parseSince, parseTrendSort } from './query';

describe('query parsing', () => {
  it('parses platforms case-insensitively and rejects unknown values', () => {
    expect(parsePlatform('reddit')).toBe('REDDIT');
    expect(parsePlatform('HACKERNEWS')).toBe('HACKERNEWS');
    expect(parsePlatform('nope')).toBeUndefined();
    expect(parsePlatform(null)).toBeUndefined();
  });

  it('defaults time windows and sorts', () => {
    expect(parseSince('24h')).toBe('24h');
    expect(parseSince('7d')).toBe('7d');
    expect(parseSince('all')).toBe('all');
    expect(parseSince('nope')).toBe('all');
    expect(parseTrendSort('detectedAt')).toBe('detectedAt');
    expect(parseTrendSort('nope')).toBe('trendScore');
    expect(parsePostSort('score')).toBe('score');
    expect(parsePostSort('nope')).toBe('scrapedAt');
  });

  it('parses pages and falls back to zero', () => {
    expect(parsePage('3')).toBe(3);
    expect(parsePage('0')).toBe(0);
    expect(parsePage('-1')).toBe(0);
    expect(parsePage('abc')).toBe(0);
    expect(parsePage(null)).toBe(0);
  });
});
```

- [ ] **Step 2: Write the failing ApiService tests**

Use `provideHttpClient()` and `provideHttpClientTesting()`.
Call `http.verify()` in `afterEach`.

```ts
it('getStats calls GET /api/stats', () => {
  api.getStats().subscribe();
  const request = http.expectOne('/api/stats');
  expect(request.request.method).toBe('GET');
  request.flush(statsFixture);
});

it('getTrends sends every defined query parameter', () => {
  api.getTrends({
    page: 2,
    size: 20,
    platform: 'REDDIT',
    since: '7d',
    sort: 'detectedAt',
    direction: 'desc',
  }).subscribe();
  const request = http.expectOne((candidate) => candidate.url === '/api/trends');
  expect(request.request.method).toBe('GET');
  expect(request.request.params.get('page')).toBe('2');
  expect(request.request.params.get('size')).toBe('20');
  expect(request.request.params.get('platform')).toBe('REDDIT');
  expect(request.request.params.get('since')).toBe('7d');
  expect(request.request.params.get('sort')).toBe('detectedAt');
  expect(request.request.params.get('direction')).toBe('desc');
  expect(request.request.params.has('category')).toBe(false);
  request.flush(pageResponse([]));
});

it('omits undefined, null, and empty query values', () => {
  api.getTrends({ page: 0, size: 20, platform: undefined, category: '' }).subscribe();
  const request = http.expectOne((candidate) => candidate.url === '/api/trends');
  expect(request.request.params.get('page')).toBe('0');
  expect(request.request.params.get('size')).toBe('20');
  expect(request.request.params.has('platform')).toBe(false);
  expect(request.request.params.has('category')).toBe(false);
  request.flush(pageResponse([]));
});

it('getTrend calls GET /api/trends/:id', () => {
  api.getTrend(42).subscribe();
  const request = http.expectOne('/api/trends/42');
  expect(request.request.method).toBe('GET');
  request.flush(trendDetailFixture);
});

it('getPosts sends paging and filters', () => {
  api.getPosts({ page: 1, size: 20, platform: 'HACKERNEWS', since: '24h', sort: 'score', direction: 'desc' }).subscribe();
  const request = http.expectOne((candidate) => candidate.url === '/api/posts');
  expect(request.request.params.get('page')).toBe('1');
  expect(request.request.params.get('platform')).toBe('HACKERNEWS');
  expect(request.request.params.get('since')).toBe('24h');
  expect(request.request.params.get('sort')).toBe('score');
  request.flush(pageResponse([postFixture]));
});

it('runCycle calls POST /api/scrape/run', () => {
  api.runCycle().subscribe();
  const request = http.expectOne('/api/scrape/run');
  expect(request.request.method).toBe('POST');
  expect(request.request.body).toBeNull();
  request.flush(runCycleFixture);
});
```

- [ ] **Step 3: Write the failing interceptor tests**

Configure the test with `provideHttpClient(withInterceptors([apiErrorInterceptor]))` and `provideHttpClientTesting()`.
Spy on `console.error` and restore it after each test.

```ts
it('preserves the backend ApiError message, status, and path', () => {
  let received: unknown;
  api.getStats().subscribe({ error: (error) => (received = error) });

  const request = http.expectOne('/api/stats');
  request.flush(
    {
      timestamp: '2026-12-05T12:00:00',
      status: 400,
      error: 'Bad Request',
      message: 'Invalid value for platform',
      path: '/api/stats',
    },
    { status: 400, statusText: 'Bad Request' },
  );

  expect(received).toBeInstanceOf(ApiRequestError);
  const error = received as ApiRequestError;
  expect(error.status).toBe(400);
  expect(error.message).toBe('Invalid value for platform');
  expect(error.path).toBe('/api/stats');
  expect(console.error).toHaveBeenCalled();
});

it('turns a network failure into a status 0 ApiRequestError', () => {
  let received: unknown;
  api.getStats().subscribe({ error: (error) => (received = error) });

  const request = http.expectOne('/api/stats');
  request.error(new ProgressEvent('error'));

  expect(received).toBeInstanceOf(ApiRequestError);
  const error = received as ApiRequestError;
  expect(error.status).toBe(0);
  expect(error.message).toBe('Cannot reach the backend. Check that the API is running.');
});
```

- [ ] **Step 4: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "query parsing"`
Expected: FAIL because `./query` does not exist.

Run: `npm test -- --watch=false --filter "ApiService"`
Expected: FAIL because `./api.service` does not exist.

Run: `npm test -- --watch=false --filter "apiErrorInterceptor"`
Expected: FAIL because `./api-error.interceptor` does not exist.

- [ ] **Step 5: Implement the API models**

In `api.models.ts`, define the exact union types and interfaces from the design doc.
Use `PLATFORMS = ['REDDIT', 'HACKERNEWS', 'PRODUCTHUNT'] as const`.
`TrendQuery` and `PostQuery` contain only optional fields.
`TrendSummary.id` and `RelatedPost.id` are `number`.
`TrendDetail.analysisId` and `PostSummary.contentPreview` are nullable.
`StatsResponse.postsByPlatform` is `Record<Platform, number>`.
`StatsResponse.lastScrapedAtByPlatform` is `Partial<Record<Platform, string>>`.
`RunCycleResponse.scrapeResults` is `Partial<Record<Platform, number>>`.

- [ ] **Step 6: Implement query parsing**

`parsePlatform` trims, uppercases, and returns a `Platform` only for `REDDIT`, `HACKERNEWS`, or `PRODUCTHUNT`.
`parseSince` returns `24h` or `7d` for those values and `all` otherwise.
`parseTrendSort` returns `detectedAt` or `mentionCount` for those values and `trendScore` otherwise.
`parsePostSort` returns `score` or `postedAt` for those values and `scrapedAt` otherwise.
`parsePage` accepts only a non-negative integer and returns `0` for everything else.

- [ ] **Step 7: Implement the error type and interceptor**

`ApiRequestError` extends `Error` and sets `name = 'ApiRequestError'`.
`errorMessage` returns an `ApiRequestError` message, then an `Error` message, then the fallback.
`toRequestError` returns an existing `ApiRequestError` or wraps any other value with status `0`.
The interceptor handles only `HttpErrorResponse`.
Prefer `error.error.message` when it is a non-empty string.
Use `Cannot reach the backend. Check that the API is running.` for status `0`.
Use `error.message` or `Request failed.` as the other fallback.
Log once with `console.error('API request failed', req.method, req.url, error.status)`.
Rethrow an `ApiRequestError` carrying the body `path` or the request URL.

- [ ] **Step 8: Implement ApiService**

`ApiService` is `@Injectable({ providedIn: 'root' })` and injects `HttpClient`.
Build query strings with a private `params(query: object): HttpParams`.
Skip `undefined`, `null`, and `''`.
Use relative URLs exactly: `/api/stats`, `/api/trends`, `/api/trends/${id}`, `/api/posts`, `/api/scrape/run`.
`runCycle` uses `POST` with no body.

- [ ] **Step 9: Create typed fixtures**

`statsFixture` uses `totalPosts: 1234`, `postsByPlatform: { REDDIT: 980, HACKERNEWS: 210, PRODUCTHUNT: 44 }`, `activeTrends: 7`, `totalTrends: 42`, `lastAnalysisAt: '2026-12-05T10:00:00'`, and a populated `lastScrapedAtByPlatform`.
`trendSummary(overrides = {})` is a function that returns a valid `TrendSummary` with id `1`, topic `Open source agent frameworks`, category `AI`, summary `Teams are consolidating around a small set of agent frameworks.`, mentionCount `12`, trendScore `0.92`, signalPercent `92`, primaryPlatform `REDDIT`, and detectedAt `2026-12-05T09:00:00`.
`trendDetailFixture` is a `TrendDetail` value that extends `trendSummary()` with reasoning `The reasoning behind this trend is a real cluster of related posts.`, analysisId `9`, one resolved related post, and unresolvedRelatedIds `['seed-unresolved']`.
`postFixture` is a `PostSummary` value with title `Fixture post`, externalId `seed-1`, platform `REDDIT`, url `https://example.com/seed-1`, author `analyst`, score `420`, commentCount `38`, subReddit `programming`, contentPreview `A seeded post about agent frameworks.`, postedAt `2026-12-05T08:00:00`, and scrapedAt `2026-12-05T09:00:00`.
`pageResponse(content, overrides)` returns `{ content, page: 0, size: 20, totalElements: content.length, totalPages: content.length > 0 ? 1 : 0 }` merged with the overrides.
`runCycleFixture` is a `RunCycleResponse` value `{ scrapeResults: { REDDIT: 5, HACKERNEWS: 0, PRODUCTHUNT: 0 }, analyzedPosts: 5, analysisId: 9 }`.
`runCycleFixture`, `statsFixture`, `trendDetailFixture`, and `postFixture` are constants, not functions.
The reasoning contains the exact phrase `The reasoning` and the post title contains the exact phrase `Fixture post` because later tasks assert those substrings.

- [ ] **Step 10: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "query parsing"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "ApiService"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "apiErrorInterceptor"`
Expected: PASS.

- [ ] **Step 11: Commit**

```bash
git add src/app/core/api src/app/testing/fixtures.ts
git commit -m "feat: add typed dashboard API client"
```

---

### Task 2: Formatting Utilities

**Files:**
- Create: `src/app/core/format/format.ts`
- Test: `src/app/core/format/format.spec.ts`

**Interfaces:**
- Consumes: `Platform` from Task 1.
- Produces:
  - `PLATFORM_LABELS: Record<Platform, string>`.
  - `formatPlatform(platform: Platform | null | undefined): string`.
  - `formatNumber(value: number): string`.
  - `formatPercent(value: number): string`.
  - `formatDateTime(value: string | null | undefined): string`.
  - `formatRelativeTime(value: string | null | undefined, now?: Date): string`.

- [ ] **Step 1: Write the failing format tests**

```ts
import {
  formatDateTime,
  formatNumber,
  formatPercent,
  formatPlatform,
  formatRelativeTime,
} from './format';

describe('format', () => {
  it('formats counts with thousands separators', () => {
    expect(formatNumber(1234)).toBe('1,234');
  });

  it('formats platform labels and unknown platforms', () => {
    expect(formatPlatform('REDDIT')).toBe('Reddit');
    expect(formatPlatform('HACKERNEWS')).toBe('Hacker News');
    expect(formatPlatform('PRODUCTHUNT')).toBe('Product Hunt');
    expect(formatPlatform(null)).toBe('Unknown');
  });

  it('formats percentages by rounding', () => {
    expect(formatPercent(92.6)).toBe('93%');
  });

  it('formats exact timestamps in local time', () => {
    const formatted = formatDateTime('2026-12-02T08:00:00');
    expect(formatted).toContain('Dec 2, 2026');
    expect(formatted).toContain('8:00');
  });

  it('returns Unknown for missing or invalid timestamps', () => {
    expect(formatDateTime(null)).toBe('Unknown');
    expect(formatDateTime('not-a-date')).toBe('Unknown');
    expect(formatRelativeTime(undefined)).toBe('Unknown');
  });

  it('formats relative times at the spec thresholds', () => {
    const now = new Date('2026-12-05T12:00:00');
    expect(formatRelativeTime('2026-12-05T11:59:40', now)).toBe('now');
    expect(formatRelativeTime('2026-12-05T11:55:00', now)).toBe('5m ago');
    expect(formatRelativeTime('2026-12-05T09:00:00', now)).toBe('3h ago');
    expect(formatRelativeTime('2026-12-03T12:00:00', now)).toBe('2d ago');
  });
});
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `npm test -- --watch=false --filter "format"`
Expected: FAIL because `./format` does not exist.

- [ ] **Step 3: Implement the formatters**

Use `new Intl.NumberFormat('en-US')` for numbers.
Use `new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: 'numeric', minute: '2-digit' })` for exact timestamps.
`formatRelativeTime` returns `now` below one minute, then floored minutes below 60, then floored hours below 24, then floored days.
A timestamp in the future returns `now`.
Invalid or missing dates return `Unknown`.
`formatPercent` rounds and appends `%`.

- [ ] **Step 4: Run the test to verify it passes**

Run: `npm test -- --watch=false --filter "format"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/app/core/format
git commit -m "feat: add dashboard formatting helpers"
```

---

### Task 3: Shared Primitives

**Files:**
- Create: `src/app/shared/icon/icon.ts`
- Create: `src/app/shared/platform-badge/platform-badge.ts`
- Create: `src/app/shared/signal-bar/signal-bar.ts`
- Create: `src/app/shared/stat-tile/stat-tile.ts`
- Test: `src/app/shared/icon/icon.spec.ts`
- Test: `src/app/shared/platform-badge/platform-badge.spec.ts`
- Test: `src/app/shared/signal-bar/signal-bar.spec.ts`
- Test: `src/app/shared/stat-tile/stat-tile.spec.ts`

**Interfaces:**
- Consumes: `Platform` and `formatPlatform` from Tasks 1 and 2.
- Produces:
  - `IconName` union and `Icon` with `name = input.required<IconName>()` and `size = input(16)`.
  - `PlatformBadge` with `platform = input<Platform | null>(null)`.
  - `SignalBar` with `percent = input.required<number>()`.
  - `StatTile` with `label = input.required<string>()`, `value = input.required<string>()`, and `caption = input('')`.

- [ ] **Step 1: Write the failing primitive tests**

`icon.spec.ts`:

```ts
it('renders an inline svg and hides it from assistive technology', () => {
  const fixture = TestBed.createComponent(Icon);
  fixture.componentRef.setInput('name', 'dashboard');
  fixture.detectChanges();
  const svg = fixture.nativeElement.querySelector('svg') as SVGElement;
  expect(svg).not.toBeNull();
  expect(svg.getAttribute('aria-hidden')).toBe('true');
  expect(svg.querySelectorAll('rect').length).toBe(4);
});
```

`platform-badge.spec.ts`:

```ts
it('renders the platform label and tone', () => {
  const fixture = TestBed.createComponent(PlatformBadge);
  fixture.componentRef.setInput('platform', 'HACKERNEWS');
  fixture.detectChanges();
  const badge = fixture.nativeElement.querySelector('.platform-badge') as HTMLElement;
  expect(badge.textContent).toContain('Hacker News');
  expect(badge.getAttribute('data-platform')).toBe('HACKERNEWS');
});

it('renders Unknown with the none tone for a null platform', () => {
  const fixture = TestBed.createComponent(PlatformBadge);
  fixture.detectChanges();
  const badge = fixture.nativeElement.querySelector('.platform-badge') as HTMLElement;
  expect(badge.textContent).toContain('Unknown');
  expect(badge.getAttribute('data-platform')).toBe('none');
});
```

`signal-bar.spec.ts`:

```ts
it('renders the visible percentage and bar width', () => {
  const fixture = TestBed.createComponent(SignalBar);
  fixture.componentRef.setInput('percent', 92);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('92%');
  const fill = fixture.nativeElement.querySelector('.signal-bar__fill') as HTMLElement;
  expect(fill.style.width).toBe('92%');
});

it('clamps values into 0 to 100', () => {
  const fixture = TestBed.createComponent(SignalBar);
  fixture.componentRef.setInput('percent', 150);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('100%');
  fixture.componentRef.setInput('percent', -5);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('0%');
});
```

`stat-tile.spec.ts`:

```ts
it('renders a label, value, and optional caption', () => {
  const fixture = TestBed.createComponent(StatTile);
  fixture.componentRef.setInput('label', 'Posts scraped');
  fixture.componentRef.setInput('value', '1,234');
  fixture.componentRef.setInput('caption', 'All platforms');
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('Posts scraped');
  expect(fixture.nativeElement.textContent).toContain('1,234');
  expect(fixture.nativeElement.textContent).toContain('All platforms');
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "Icon"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "PlatformBadge"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "SignalBar"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "StatTile"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement the icon set**

Use a 24 by 24 `viewBox`, `fill="none"`, `stroke="currentColor"`, `stroke-width="2"`, `stroke-linecap="round"`, and `stroke-linejoin="round"`.
The union is `dashboard`, `trends`, `activity`, `refresh`, `play`, `arrow-left`, `external-link`, `chevron-left`, and `chevron-right`.
Use the Lucide outline geometry for each name.
Render exactly one icon with `@switch`.
Always set `aria-hidden="true"` on the `svg`.

- [ ] **Step 4: Implement the primitives**

`PlatformBadge` renders `.platform-badge` with `data-platform` equal to the platform or `none`, a decorative dot, and the `formatPlatform` label.
`SignalBar` renders a `.signal-bar` track with a `.signal-bar__fill` width and a visible `.signal-bar__value` percentage.
The track is `aria-hidden="true"` because the percentage text carries the meaning.
Round and clamp the percentage to `0..100`.
`StatTile` renders an article with `.stat-tile__label`, `.stat-tile__value`, and `.stat-tile__caption` only when a caption exists.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "Icon"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "PlatformBadge"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "SignalBar"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "StatTile"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/app/shared/icon src/app/shared/platform-badge src/app/shared/signal-bar src/app/shared/stat-tile
git commit -m "feat: add dashboard presentation primitives"
```

---

### Task 4: Shared Page Structure and States

**Files:**
- Create: `src/app/shared/page-header/page-header.ts`
- Create: `src/app/shared/pagination/pagination.ts`
- Create: `src/app/shared/empty-state/empty-state.ts`
- Create: `src/app/shared/error-state/error-state.ts`
- Test: `src/app/shared/page-header/page-header.spec.ts`
- Test: `src/app/shared/pagination/pagination.spec.ts`
- Test: `src/app/shared/empty-state/empty-state.spec.ts`
- Test: `src/app/shared/error-state/error-state.spec.ts`

**Interfaces:**
- Consumes: `Icon` from Task 3.
- Produces:
  - `PageHeader` with `title = input.required<string>()`, `subtitle = input('')`, and an action content slot.
  - `Pagination` with `page`, `size`, `totalElements`, `totalPages` inputs and `pageChange = output<number>()`.
  - `EmptyState` with `title`, `message` inputs and an action content slot.
  - `ErrorState` with `message`, `status = input<number | null>(null)` inputs and `retry = output<void>()`.

- [ ] **Step 1: Write the failing structure tests**

`pagination.spec.ts`:

```ts
it('renders the visible range and disables previous on the first page', () => {
  const fixture = TestBed.createComponent(Pagination);
  fixture.componentRef.setInput('page', 0);
  fixture.componentRef.setInput('size', 20);
  fixture.componentRef.setInput('totalElements', 23);
  fixture.componentRef.setInput('totalPages', 2);
  fixture.detectChanges();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('1-20 of 23');
  expect(text).toContain('Page 1 of 2');
  const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
  expect(buttons[0].disabled).toBe(true);
  expect(buttons[1].disabled).toBe(false);
});

it('emits the next page and disables next on the last page', () => {
  const fixture = TestBed.createComponent(Pagination);
  fixture.componentRef.setInput('page', 0);
  fixture.componentRef.setInput('size', 20);
  fixture.componentRef.setInput('totalElements', 23);
  fixture.componentRef.setInput('totalPages', 2);
  fixture.detectChanges();
  const emitted: number[] = [];
  fixture.componentInstance.pageChange.subscribe((page) => emitted.push(page));
  const buttons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
  buttons[1].click();
  expect(emitted).toEqual([1]);

  fixture.componentRef.setInput('page', 1);
  fixture.detectChanges();
  const lastPageButtons = fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>;
  expect(lastPageButtons[1].disabled).toBe(true);
});

it('renders 0 of 0 for an empty result', () => {
  const fixture = TestBed.createComponent(Pagination);
  fixture.componentRef.setInput('page', 0);
  fixture.componentRef.setInput('size', 20);
  fixture.componentRef.setInput('totalElements', 0);
  fixture.componentRef.setInput('totalPages', 0);
  fixture.detectChanges();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('0 of 0');
  expect(text).toContain('Page 1 of 1');
});
```

`page-header.spec.ts`:

```ts
@Component({
  imports: [PageHeader],
  template: `<app-page-header title="Dashboard" subtitle="Live"><button>Refresh</button></app-page-header>`,
})
class PageHeaderHost {}

it('renders the title, subtitle, and projected actions', () => {
  const fixture = TestBed.createComponent(PageHeaderHost);
  fixture.detectChanges();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Dashboard');
  expect(text).toContain('Live');
  expect(fixture.nativeElement.querySelector('button')?.textContent).toContain('Refresh');
});
```

`empty-state.spec.ts`:

```ts
it('renders a title, message, and projected action', () => {
  const fixture = TestBed.createComponent(EmptyState);
  fixture.componentRef.setInput('title', 'No trends yet');
  fixture.componentRef.setInput('message', 'Run a research cycle.');
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('No trends yet');
  expect(fixture.nativeElement.textContent).toContain('Run a research cycle.');
});
```

`error-state.spec.ts`:

```ts
it('renders the status and message and emits retry', () => {
  const fixture = TestBed.createComponent(ErrorState);
  fixture.componentRef.setInput('status', 500);
  fixture.componentRef.setInput('message', 'Stats are unavailable');
  fixture.detectChanges();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('500');
  expect(text).toContain('Stats are unavailable');
  let retried = false;
  fixture.componentInstance.retry.subscribe(() => (retried = true));
  (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
  expect(retried).toBe(true);
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "Pagination"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "PageHeader"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "EmptyState"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "ErrorState"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement Pagination**

Render a `nav` with `aria-label="Pagination"`.
Show `${start}-${end} of ${total}` and `Page ${page + 1} of ${Math.max(1, totalPages)}`.
Use two buttons with `aria-label="Previous page"` and `aria-label="Next page"`.
Disable previous when `page <= 0` and next when `page >= totalPages - 1` or `totalPages === 0`.
Emit `page - 1` and `page + 1` respectively.
For zero total elements, render `0 of 0`.

- [ ] **Step 4: Implement PageHeader, EmptyState, and ErrorState**

`PageHeader` renders the title as `h1`, the optional subtitle, and an actions container with `ng-content`.
`EmptyState` renders a titled section with an optional message and an action slot.
`ErrorState` renders a `role="alert"` section with the status code, the message, and a Retry button that emits `retry`.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "Pagination"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "PageHeader"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "EmptyState"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "ErrorState"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/app/shared/page-header src/app/shared/pagination src/app/shared/empty-state src/app/shared/error-state
git commit -m "feat: add shared page structure and state components"
```

---

### Task 5: Run-Cycle Service and Controls

**Files:**
- Create: `src/app/shared/run-cycle/run-cycle.service.ts`
- Create: `src/app/shared/run-cycle-button/run-cycle-button.ts`
- Create: `src/app/shared/run-cycle-panel/run-cycle-panel.ts`
- Test: `src/app/shared/run-cycle/run-cycle.service.spec.ts`
- Test: `src/app/shared/run-cycle-button/run-cycle-button.spec.ts`
- Test: `src/app/shared/run-cycle-panel/run-cycle-panel.spec.ts`

**Interfaces:**
- Consumes: `ApiService`, `ApiRequestError`, `errorMessage`, `PLATFORMS`, `PLATFORM_LABELS`, and `Icon`.
- Produces:
  - `RunCycleService` with `running`, `result`, `error`, and `elapsedSeconds` signals, `completed: Subject<RunCycleResponse>`, and `start(): void`.
  - `RunCycleButton` with no inputs.
  - `RunCyclePanel` with no inputs.

- [ ] **Step 1: Write the failing RunCycleService tests**

```ts
it('starts a cycle, exposes the result, and emits completion', () => {
  const completed: RunCycleResponse[] = [];
  service.completed.subscribe((result) => completed.push(result));
  api.runCycle.mockReturnValue(of(runCycleFixture));

  service.start();

  expect(api.runCycle).toHaveBeenCalledOnce();
  expect(service.running()).toBe(false);
  expect(service.result()).toEqual(runCycleFixture);
  expect(completed).toEqual([runCycleFixture]);
});

it('ignores a second start while a cycle is running', () => {
  const pending = new Subject<RunCycleResponse>();
  api.runCycle.mockReturnValue(pending.asObservable());

  service.start();
  service.start();

  expect(api.runCycle).toHaveBeenCalledOnce();
  expect(service.running()).toBe(true);
  pending.next(runCycleFixture);
  pending.complete();
  expect(service.running()).toBe(false);
});

it('exposes the error message when the cycle fails', () => {
  api.runCycle.mockReturnValue(throwError(() => new ApiRequestError(500, 'Cycle failed')));

  service.start();

  expect(service.running()).toBe(false);
  expect(service.error()).toBe('Cycle failed');
  expect(service.result()).toBeNull();
});

it('tracks elapsed seconds while running', () => {
  vi.useFakeTimers();
  const pending = new Subject<RunCycleResponse>();
  api.runCycle.mockReturnValue(pending.asObservable());

  service.start();
  vi.advanceTimersByTime(2000);

  expect(service.elapsedSeconds()).toBe(2);
  pending.next(runCycleFixture);
  pending.complete();
  vi.useRealTimers();
});
```

`run-cycle-button.spec.ts`:

```ts
it('calls start and shows the running state', () => {
  const runCycle = { running: signal(false), start: vi.fn() };
  TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
  const fixture = TestBed.createComponent(RunCycleButton);
  fixture.detectChanges();

  const button = fixture.nativeElement.querySelector('button') as HTMLButtonElement;
  expect(button.textContent).toContain('Run research cycle');
  button.click();
  expect(runCycle.start).toHaveBeenCalledOnce();

  runCycle.running.set(true);
  fixture.detectChanges();
  expect(button.disabled).toBe(true);
  expect(button.textContent).toContain('Running...');
});
```

`run-cycle-panel.spec.ts`:

```ts
it('reports the in-flight status', () => {
  const runCycle = { running: signal(true), elapsedSeconds: signal(12), result: signal(null), error: signal(null), start: vi.fn() };
  TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
  const fixture = TestBed.createComponent(RunCyclePanel);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('This can take a minute');
  expect(fixture.nativeElement.textContent).toContain('12s');
});

it('lists every platform count and fills missing keys with zero', () => {
  const runCycle = {
    running: signal(false),
    elapsedSeconds: signal(0),
    result: signal({ scrapeResults: { REDDIT: 5 }, analyzedPosts: 5, analysisId: 9 }),
    error: signal(null),
    start: vi.fn(),
  };
  TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
  const fixture = TestBed.createComponent(RunCyclePanel);
  fixture.detectChanges();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Reddit');
  expect(text).toContain('5');
  expect(text).toContain('Hacker News');
  expect(text).toContain('0');
  expect(text).toContain('Product Hunt');
  expect(text).toContain('5 posts analyzed');
  expect(text).toContain('Analysis #9');
});

it('says no new posts were found when every count is zero', () => {
  const runCycle = {
    running: signal(false),
    elapsedSeconds: signal(0),
    result: signal({ scrapeResults: {}, analyzedPosts: 0, analysisId: null }),
    error: signal(null),
    start: vi.fn(),
  };
  TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
  const fixture = TestBed.createComponent(RunCyclePanel);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('No new posts were found.');
});

it('renders an error with a retry action', () => {
  const runCycle = { running: signal(false), elapsedSeconds: signal(0), result: signal(null), error: signal('Cycle failed'), start: vi.fn() };
  TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
  const fixture = TestBed.createComponent(RunCyclePanel);
  fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('Cycle failed');
  (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
  expect(runCycle.start).toHaveBeenCalledOnce();
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "RunCycleService"`
Expected: FAIL because the service does not exist.

Run: `npm test -- --watch=false --filter "RunCycleButton"`
Expected: FAIL because the component does not exist.

Run: `npm test -- --watch=false --filter "RunCyclePanel"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement RunCycleService**

`start()` returns immediately when `running()` is true.
It clears `result` and `error`, sets `running` to true, records the start time, and starts a one-second interval that updates `elapsedSeconds`.
On success it stops the interval, stores the result, clears `running`, and emits on `completed`.
On failure it stops the interval, stores `errorMessage(error)`, clears `running`, and leaves `result` null.
The interval is always cleared exactly once.
Do not use `setTimeout` for the request or add a client-side timeout.

- [ ] **Step 4: Implement RunCycleButton and RunCyclePanel**

The button is a primary button inside an `app-run-cycle-button` host.
It is disabled while `running()` is true.
While running it shows a decorative spinner plus `Running...`; otherwise it shows the play icon plus `Run research cycle`.
The panel renders nothing outside a run state.
While running it renders a `role="status"` line containing `Scraping and analyzing. This can take a minute.` and the elapsed seconds as `{{ elapsedSeconds }}s`.
On success it renders a labelled result panel titled `Research cycle complete` with all three platform counts, `{{ analyzedPosts }} posts analyzed`, `Analysis #{{ analysisId }}` only when the id is not null, and the all-zero message `No new posts were found.`.
On failure it renders a `role="alert"` panel with the message and a Retry button that calls `start()`.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "RunCycleService"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "RunCycleButton"`
Expected: PASS.

Run: `npm test -- --watch=false --filter "RunCyclePanel"`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/app/shared/run-cycle src/app/shared/run-cycle-button src/app/shared/run-cycle-panel
git commit -m "feat: add shared run-cycle state and controls"
```

---

### Task 6: Dashboard Page

**Files:**
- Create: `src/app/features/dashboard/dashboard.page.ts`
- Create: `src/app/features/dashboard/dashboard.page.html`
- Create: `src/app/features/dashboard/dashboard.page.css`
- Test: `src/app/features/dashboard/dashboard.page.spec.ts`

**Interfaces:**
- Consumes: `ApiService`, `RunCycleService`, `PageHeader`, `StatTile`, `PlatformBadge`, `SignalBar`, `EmptyState`, `ErrorState`, `Icon`, `PLATFORMS`, and all formatters.
- Produces: `DashboardPage` as a standalone component with selector `app-dashboard-page`.

- [ ] **Step 1: Write the failing DashboardPage tests**

Mock `ApiService` with `{ getStats: vi.fn(), getTrends: vi.fn(), runCycle: vi.fn(), getTrend: vi.fn(), getPosts: vi.fn() }`.
Provide it with `{ provide: ApiService, useValue: api }`.
Provide `provideRouter([])` for the trend links.
Create the component, call `fixture.detectChanges()`, and call `await fixture.whenStable()` before reading the DOM.

```ts
it('renders stats, platform bars, and top trends', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('1,234');
  expect(text).toContain('7');
  expect(text).toContain('42');
  expect(text).toContain('Posts by platform');
  expect(text).toContain('Reddit');
  expect(text).toContain('Hacker News');
  expect(text).toContain('Product Hunt');
  const trendLink = fixture.nativeElement.querySelector('.trend-list a') as HTMLAnchorElement;
  expect(trendLink.textContent).toContain('Open source agent frameworks');
  expect(trendLink.getAttribute('href')).toBe('/trends/1');
});

it('shows a stats error without hiding successful trends', async () => {
  api.getStats.mockReturnValue(throwError(() => new ApiRequestError(500, 'Stats down')));
  api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Stats down');
  expect(text).toContain('Open source agent frameworks');
});

it('renders a missing platform count as zero', async () => {
  api.getStats.mockReturnValue(
    of({ ...statsFixture, postsByPlatform: { REDDIT: 5 } as StatsResponse['postsByPlatform'] }),
  );
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const rows = Array.from(fixture.nativeElement.querySelectorAll('.platform-bar')) as HTMLElement[];
  const productHunt = rows.find((row) => row.textContent?.includes('Product Hunt'));
  expect(productHunt?.textContent).toContain('0');
});

it('renders an empty trends state', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect(fixture.nativeElement.textContent).toContain('No trends yet');
});

it('runs a cycle and refreshes stats and trends', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
  api.runCycle.mockReturnValue(of(runCycleFixture));
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();

  const runButton = fixture.nativeElement.querySelector('app-run-cycle-button button') as HTMLButtonElement;
  runButton.click();
  fixture.detectChanges();
  await fixture.whenStable();

  expect(fixture.nativeElement.textContent).toContain('Research cycle complete');
  expect(api.getStats).toHaveBeenCalledTimes(2);
  expect(api.getTrends).toHaveBeenCalledTimes(2);
});

it('marks the panels busy while loading', async () => {
  const pending = new Subject<StatsResponse>();
  api.getStats.mockReturnValue(pending.asObservable());
  api.getTrends.mockReturnValue(new Subject<PageResponse<TrendSummary>>().asObservable());
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const panels = fixture.nativeElement.querySelectorAll('.panel') as NodeListOf<HTMLElement>;
  expect(Array.from(panels).some((panel) => panel.getAttribute('aria-busy') === 'true')).toBe(true);
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "DashboardPage"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement the dashboard state**

`DashboardPage` loads stats and the first page of top trends on `ngOnInit`.
Call `api.getTrends({ page: 0, size: 10, sort: 'trendScore', direction: 'desc' })`.
Keep `stats`, `trends`, `statsLoading`, `trendsLoading`, `statsError`, `trendsError`, and `lastUpdated` as signals.
Each loader increments a private request counter and ignores a response when a newer request has started.
On success, set the data, clear that section's error, set its loading flag to false, and update `lastUpdated`.
On failure, store `toRequestError(error)` and set the loading flag to false.
`refresh()` starts both loaders.
Subscribe to `runCycle.completed` with `takeUntilDestroyed` and call `refresh()`.
Do not clear previous data while a refresh is running.

- [ ] **Step 4: Implement the dashboard computed values**

`totalPosts`, `activeTrends`, and `totalTrends` default to 0 when stats are missing.
`platformRows` maps all three `PLATFORMS` to `{ platform, count, percent }`.
Use `stats?.postsByPlatform?.[platform] ?? 0`.
Use `totalPosts > 0 ? Math.round((count / totalPosts) * 100) : 0`.
Sort descending by count, preserving platform order on ties.
`lastAnalysisLabel` returns `Never` for null and otherwise `formatRelativeTime`.
`lastAnalysisExact` returns the exact timestamp or `Unknown`.

- [ ] **Step 5: Implement the dashboard template**

Place a `PageHeader` with the title `Dashboard`, a last-updated subtitle, a Refresh button, and the run-cycle button.
Place `RunCyclePanel` below the header.
Render four `StatTile`s: Posts scraped, Active trends with the 24-hour caption, Total trends, and Last analysis with the exact timestamp as its caption.
Render a two-panel grid below.
Each panel wrapper uses the class `panel` so tests can assert `aria-busy`.
The platform panel heading is `Posts by platform`.
Each platform row uses the class `platform-bar` and shows its label, count, and percentage.
The trends panel heading is `Top trends`.
The trends panel list uses the class `trend-list`.
The trends panel shows the first 10 trends with rank, topic link, platform badge, category, mention count, and signal bar.
Show the panel-level error state inside the affected panel only.
Show a skeleton only when loading with no data.
Show the empty state titled `No trends yet` with a run-cycle action when the trend list is empty.
Set `aria-busy` on each panel from its loading signal.

- [ ] **Step 6: Style the dashboard layout**

Use a four-column KPI grid at desktop widths, two columns below 1024px, and one column below 768px.
Use a two-column panel grid at desktop widths and one column below 1024px.
Constrain platform bars so names and counts do not collapse.
Clamp the trend summary to one line with a `title` tooltip.
Do not set fixed pixel heights that break with long text.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "DashboardPage"`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add src/app/features/dashboard
git commit -m "feat: add the research dashboard page"
```

---

### Task 7: Trends List Page

**Files:**
- Create: `src/app/features/trends/trends.page.ts`
- Create: `src/app/features/trends/trends.page.html`
- Create: `src/app/features/trends/trends.page.css`
- Test: `src/app/features/trends/trends.page.spec.ts`

**Interfaces:**
- Consumes: `ApiService`, `PageHeader`, `Pagination`, `EmptyState`, `ErrorState`, `PlatformBadge`, `SignalBar`, `Icon`, `parsePage`, `parsePlatform`, `parseSince`, `parseTrendSort`, and the formatters.
- Produces: `TrendsPage` as a standalone component with selector `app-trends-page`.

- [ ] **Step 1: Write the failing TrendsPage tests**

Create a route stub with `queryParamMap` backed by a `BehaviorSubject<ParamMap>` seeded with `convertToParamMap({})` so tests can emit before or after component creation.
Provide it with `{ provide: ActivatedRoute, useValue: route }`.
Provide `provideRouter([])`.
Spy on `TestBed.inject(Router).navigate` and resolve `true` with `mockReturnValue(Promise.resolve(true))`.
Create the component and call `fixture.detectChanges()`.

```ts
it('loads the default filters and renders rows', async () => {
  api.getTrends.mockReturnValue(of(pageResponse([trendSummary()], { page: 0, size: 20, totalElements: 23, totalPages: 2 })));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  expect(api.getTrends).toHaveBeenCalledWith({
    page: 0,
    size: 20,
    platform: undefined,
    since: undefined,
    sort: 'trendScore',
    direction: 'desc',
  });
  const link = fixture.nativeElement.querySelector('tbody a') as HTMLAnchorElement;
  expect(link.textContent).toContain('Open source agent frameworks');
  expect(link.getAttribute('href')).toBe('/trends/1');
  expect(fixture.nativeElement.textContent).toContain('1-20 of 23');
});

it('writes a platform change to the router and resets the page', async () => {
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  const select = fixture.nativeElement.querySelector('select#platform') as HTMLSelectElement;
  select.value = 'REDDIT';
  select.dispatchEvent(new Event('change'));

  expect(navigate).toHaveBeenCalledWith([], {
    relativeTo: route,
    queryParams: { platform: 'REDDIT', page: 0 },
    queryParamsHandling: 'merge',
  });
});

it('parses invalid query values to defaults', async () => {
  queryParams.next(convertToParamMap({ platform: 'garbage', page: '-4', since: 'nope', sort: 'nope' }));
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  expect(api.getTrends).toHaveBeenCalledWith({
    page: 0,
    size: 20,
    platform: undefined,
    since: undefined,
    sort: 'trendScore',
    direction: 'desc',
  });
});

it('resets every filter from the URL', async () => {
  queryParams.next(convertToParamMap({ platform: 'REDDIT', since: '24h', sort: 'detectedAt', page: '2' }));
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  (fixture.nativeElement.querySelector('.filters__reset') as HTMLButtonElement).click();
  expect(navigate).toHaveBeenCalledWith([], { relativeTo: route, queryParams: {} });
});

it('renders an empty result with a reset action', async () => {
  api.getTrends.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect(fixture.nativeElement.textContent).toContain('No trends match these filters');
});

it('renders an error with the API message and status', async () => {
  api.getTrends.mockReturnValue(throwError(() => new ApiRequestError(400, 'Invalid value')));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('400');
  expect(text).toContain('Invalid value');
});

it('keeps the table busy while a new page loads', async () => {
  const pending = new Subject<PageResponse<TrendSummary>>();
  api.getTrends
    .mockReturnValueOnce(of(pageResponse([trendSummary()])))
    .mockReturnValueOnce(pending.asObservable());
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  queryParams.next(convertToParamMap({ page: '1' }));
  fixture.detectChanges();
  await fixture.whenStable();

  const wrapper = fixture.nativeElement.querySelector('.table-wrap') as HTMLElement;
  expect(wrapper.getAttribute('aria-busy')).toBe('true');
  expect(wrapper.textContent).toContain('Open source agent frameworks');
});

it('ignores a superseded response', async () => {
  const first = new Subject<PageResponse<TrendSummary>>();
  const second = new Subject<PageResponse<TrendSummary>>();
  api.getTrends
    .mockReturnValueOnce(first.asObservable())
    .mockReturnValueOnce(second.asObservable());
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();

  queryParams.next(convertToParamMap({ platform: 'REDDIT' }));
  fixture.detectChanges();

  second.next(pageResponse([trendSummary({ id: 2, topic: 'Newest result' })]));
  second.complete();
  first.next(pageResponse([trendSummary({ id: 1, topic: 'Stale result' })]));
  first.complete();
  fixture.detectChanges();
  await fixture.whenStable();

  expect(fixture.nativeElement.textContent).toContain('Newest result');
  expect(fixture.nativeElement.textContent).not.toContain('Stale result');
});

it('navigates to the next page', async () => {
  api.getTrends.mockReturnValue(of(pageResponse([trendSummary()], { page: 0, size: 20, totalElements: 23, totalPages: 2 })));
  const fixture = TestBed.createComponent(TrendsPage);
  fixture.detectChanges();
  await fixture.whenStable();

  const buttons = fixture.nativeElement.querySelectorAll('app-pagination button') as NodeListOf<HTMLButtonElement>;
  buttons[1].click();
  expect(navigate).toHaveBeenCalledWith([], {
    relativeTo: route,
    queryParams: { page: 1 },
    queryParamsHandling: 'merge',
  });
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "TrendsPage"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement route-driven state**

Subscribe to `route.queryParamMap` with `takeUntilDestroyed`.
On every emission, parse `page`, `platform`, `since`, and `sort` with the helpers, update the signals, and call `load()`.
`size` is fixed at 20 and `direction` is fixed at `desc`.
`load()` calls `api.getTrends` with `page`, `size`, `platform`, `since` omitted when `all`, `sort`, and `direction`.
Use a request counter so an older response is ignored.
Do not clear the previous `PageResponse` while a new request is in flight; keep the rows visible and set `loading` true so the table dims.
On filter change, navigate with `queryParamsHandling: 'merge'` and `page: 0`.
Platform `All platforms` sends `platform: null`.
Time `All time` sends `since: null`.
Sort `Signal` sends `sort: null`.
Reset navigates with `{ relativeTo: route, queryParams: {} }`.
Pagination sends `page: next` and uses `null` for page 0.

- [ ] **Step 4: Implement the filter bar and table**

Render native labelled selects for platform, time window, and sort.
Show a `.filters__reset` text button only when any filter is non-default.
The table columns are Trend, Category, Platform, Mentions, Signal, Detected, and an open link.
The Trend cell shows the topic link plus a one-line summary with a `title` attribute.
The Detected cell shows relative time with the exact timestamp in `title`.
The open link uses `chevron-right` and an `aria-label` that includes the topic.
Set the table wrapper class `table-wrap` and its `aria-busy` from `loading`.
Show the error state instead of the table when a request fails.
Show the empty state titled `No trends match these filters` with a Reset action when the result is empty.
Render `Pagination` below the table with the result's page, size, total elements, and total pages.

- [ ] **Step 5: Style the trends layout**

Stack filters below 768px with full-width selects.
Keep the table inside a `.table-wrap` with `overflow-x: auto`.
Do not allow long topic or category text to widen the page.
Keep the filter bar usable while the table is busy.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "TrendsPage"`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add src/app/features/trends/trends.page.ts src/app/features/trends/trends.page.html src/app/features/trends/trends.page.css src/app/features/trends/trends.page.spec.ts
git commit -m "feat: add the filterable trends page"
```

---

### Task 8: Trend Detail Page

**Files:**
- Create: `src/app/features/trends/trend-detail.page.ts`
- Create: `src/app/features/trends/trend-detail.page.html`
- Create: `src/app/features/trends/trend-detail.page.css`
- Test: `src/app/features/trends/trend-detail.page.spec.ts`

**Interfaces:**
- Consumes: `ApiService`, `PlatformBadge`, `SignalBar`, `EmptyState`, `ErrorState`, `Icon`, and the formatters.
- Produces: `TrendDetailPage` as a standalone component with selector `app-trend-detail-page`.

- [ ] **Step 1: Write the failing TrendDetailPage tests**

Provide a route stub with `paramMap` backed by a `BehaviorSubject<ParamMap>` seeded with `convertToParamMap({ id: '1' })` so tests can emit before or after component creation.
Provide `provideRouter([])`.

```ts
it('renders the summary, reasoning, and related posts in a new tab', async () => {
  params.next(convertToParamMap({ id: '1' }));
  api.getTrend.mockReturnValue(of(trendDetailFixture));
  const fixture = TestBed.createComponent(TrendDetailPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Open source agent frameworks');
  expect(text).toContain('The reasoning');
  const link = fixture.nativeElement.querySelector('.related-post a') as HTMLAnchorElement;
  expect(link.getAttribute('target')).toBe('_blank');
  expect(link.getAttribute('rel')).toBe('noopener noreferrer');
});

it('renders the empty related-post message', async () => {
  params.next(convertToParamMap({ id: '1' }));
  api.getTrend.mockReturnValue(of({ ...trendDetailFixture, relatedPosts: [] }));
  const fixture = TestBed.createComponent(TrendDetailPage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect(fixture.nativeElement.textContent).toContain('No related posts were resolved for this trend.');
});

it('renders the not-found state for a 404', async () => {
  params.next(convertToParamMap({ id: '999' }));
  api.getTrend.mockReturnValue(throwError(() => new ApiRequestError(404, 'Trend not found')));
  const fixture = TestBed.createComponent(TrendDetailPage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Trend not found');
  expect(text).not.toContain('Retry');
});

it('skips the request for an invalid id', async () => {
  params.next(convertToParamMap({ id: 'abc' }));
  const fixture = TestBed.createComponent(TrendDetailPage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect(api.getTrend).not.toHaveBeenCalled();
  expect(fixture.nativeElement.textContent).toContain('Trend not found');
});

it('reloads when the route id changes', async () => {
  params.next(convertToParamMap({ id: '1' }));
  api.getTrend.mockReturnValue(of(trendDetailFixture));
  const fixture = TestBed.createComponent(TrendDetailPage);
  fixture.detectChanges();
  await fixture.whenStable();
  params.next(convertToParamMap({ id: '2' }));
  fixture.detectChanges();
  await fixture.whenStable();
  expect(api.getTrend).toHaveBeenCalledWith(1);
  expect(api.getTrend).toHaveBeenCalledWith(2);
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "TrendDetailPage"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement detail loading**

Subscribe to `route.paramMap` with `takeUntilDestroyed`.
Parse the id as a positive integer.
For an invalid id, set `notFound` true, stop loading, and do not call the API.
On a valid id, call `api.getTrend(id)`.
Store `trend`, `loading`, and `error` signals.
When the error status is 404, set `notFound` true and clear the error.
When the route id changes, reset the previous trend before loading the new one.

- [ ] **Step 4: Implement the detail template**

Render a back link to `/trends` with an `arrow-left` icon.
Render the topic, category badge, platform badge, detected time, mention count, and a large signal percentage with its bar.
Render the summary and a "Why it is trending" panel with the reasoning.
Render a side definition list with signal, mentions, category, platform, detected time, and analysis id when present.
Render the related posts section.
Each related post wrapper uses the class `related-post` and shows a title link with `target="_blank"` and `rel="noopener noreferrer"`, platform, `r/{{ subReddit }}` when present, author, score, comments, posted time, and scraped time.
When the list is empty, show the exact message `No related posts were resolved for this trend.`.
Show a skeleton while loading.
Show the error state with Retry for non-404 errors.
Show a dedicated `Trend not found` empty state with a back-to-trends action for 404 and invalid ids.

- [ ] **Step 5: Style the detail layout**

Use a two-column main and side layout at desktop widths and one column below 1024px.
Wrap long reasoning text without forcing horizontal scroll.
Keep related post metadata aligned and readable at 375px.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "TrendDetailPage"`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add src/app/features/trends/trend-detail.page.ts src/app/features/trends/trend-detail.page.html src/app/features/trends/trend-detail.page.css src/app/features/trends/trend-detail.page.spec.ts
git commit -m "feat: add the trend detail page"
```

---

### Task 9: Scrape Status Page

**Files:**
- Create: `src/app/features/scrape/scrape.page.ts`
- Create: `src/app/features/scrape/scrape.page.html`
- Create: `src/app/features/scrape/scrape.page.css`
- Test: `src/app/features/scrape/scrape.page.spec.ts`

**Interfaces:**
- Consumes: `ApiService`, `RunCycleService`, `PageHeader`, `Pagination`, `EmptyState`, `ErrorState`, `PlatformBadge`, `SignalBar`, `Icon`, `PLATFORMS`, `parsePlatform`, `parsePage`, and the formatters.
- Produces: `ScrapePage` as a standalone component with selector `app-scrape-page`.

- [ ] **Step 1: Write the failing ScrapePage tests**

Provide the same route stub pattern as Trends.
Mock both `getStats` and `getPosts`.

```ts
it('renders platform cards, last analysis, and recent posts', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Reddit');
  expect(text).toContain('Hacker News');
  expect(text).toContain('Product Hunt');
  expect(text).toContain('Last analysis');
  const link = fixture.nativeElement.querySelector('tbody a') as HTMLAnchorElement;
  expect(link.getAttribute('target')).toBe('_blank');
  expect(link.getAttribute('rel')).toBe('noopener noreferrer');
});

it('shows Never for missing scrape and analysis times', async () => {
  api.getStats.mockReturnValue(
    of({
      ...statsFixture,
      lastAnalysisAt: null,
      lastScrapedAtByPlatform: {},
    }),
  );
  api.getPosts.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect((fixture.nativeElement.textContent?.match(/Never/g) ?? []).length).toBeGreaterThanOrEqual(4);
});

it('writes platform and page changes to the router', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getPosts.mockReturnValue(of(pageResponse([postFixture], { totalElements: 23, totalPages: 2 })));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();

  const select = fixture.nativeElement.querySelector('select#platform') as HTMLSelectElement;
  select.value = 'HACKERNEWS';
  select.dispatchEvent(new Event('change'));
  expect(navigate).toHaveBeenCalledWith([], {
    relativeTo: route,
    queryParams: { platform: 'HACKERNEWS', page: 0 },
    queryParamsHandling: 'merge',
  });
});

it('refreshes stats and posts after a successful run', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
  api.runCycle.mockReturnValue(of(runCycleFixture));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();

  (fixture.nativeElement.querySelector('app-run-cycle-button button') as HTMLButtonElement).click();
  fixture.detectChanges();
  await fixture.whenStable();

  expect(api.getStats).toHaveBeenCalledTimes(2);
  expect(api.getPosts).toHaveBeenCalledTimes(2);
});

it('renders an empty posts state', async () => {
  api.getStats.mockReturnValue(of(statsFixture));
  api.getPosts.mockReturnValue(of(pageResponse([])));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();
  expect(fixture.nativeElement.textContent).toContain('No posts have been scraped yet');
});

it('renders a stats error without hiding posts', async () => {
  api.getStats.mockReturnValue(throwError(() => new ApiRequestError(500, 'Stats down')));
  api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
  const fixture = TestBed.createComponent(ScrapePage);
  fixture.detectChanges();
  await fixture.whenStable();
  const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
  expect(text).toContain('Stats down');
  expect(text).toContain('Fixture post');
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "ScrapePage"`
Expected: FAIL because the component does not exist.

- [ ] **Step 3: Implement scrape state**

Load stats once on `ngOnInit`.
Subscribe to `route.queryParamMap` with `takeUntilDestroyed`.
Parse `platform` and `page`.
On every query emission, load posts.
Posts use `{ page, size: 20, platform, sort: 'scrapedAt', direction: 'desc' }` with `platform` omitted when absent.
Keep `stats`, `posts`, `statsLoading`, `postsLoading`, `statsError`, `postsError`, and `lastUpdated` signals.
Use independent request counters for stats and posts and ignore superseded responses.
Do not clear the previous posts while a new request is in flight; keep the rows visible and set `postsLoading` true so the table dims.
On a successful run cycle, refresh both stats and posts.
Filter changes navigate with `queryParamsHandling: 'merge'` and `page: 0`.
Pagination sends the next page and uses `null` for page 0.
Reset is available when a platform filter is active and clears the platform while keeping the fixed sort.

- [ ] **Step 4: Implement the scrape template**

Place a `PageHeader` with the title `Scrape status`, a last-updated subtitle, Refresh, and the run-cycle button.
Place `RunCyclePanel` below the header.
Render a status strip with one card per platform and one analysis card.
Each platform card shows the label, total count, and last scraped time or `Never`.
The analysis card shows the last analysis time or `Never` and the total trend count.
Render a `platform` filter above the recent posts table.
The table columns are Title, Platform, Community, Score, Comments, Posted, and Scraped.
The title links to the original post in a new tab with `rel="noopener noreferrer"`.
The content preview is a one-line subtitle under the title when present.
Show the posts empty state titled `No posts have been scraped yet` with a run-cycle action.
Show the stats error inside the status strip only.
Render `Pagination` below the table.

- [ ] **Step 5: Style the scrape layout**

Use a responsive card grid for the status strip.
Stack the filter below 768px.
Keep the recent posts table inside a `.table-wrap`.
Do not let long titles widen the page.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `npm test -- --watch=false --filter "ScrapePage"`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add src/app/features/scrape
git commit -m "feat: add the scrape status page"
```

---

### Task 10: App Shell, Routes, Tokens, and Development Proxy

**Files:**
- Modify: `src/app/app.ts`
- Modify: `src/app/app.html`
- Modify: `src/app/app.css`
- Modify: `src/app/app.spec.ts`
- Modify: `src/app/app.config.ts`
- Modify: `src/app/app.routes.ts`
- Modify: `src/styles.css`
- Modify: `src/index.html`
- Modify: `angular.json`
- Create: `proxy.conf.json`
- Modify: `package.json` through `npm install`
- Test: `src/app/app.spec.ts`

**Interfaces:**
- Consumes: all four page components, `Icon`, and `RunCycleService`.
- Produces:
  - `App` as the running shell.
  - `routes` with `/`, `/dashboard`, `/trends`, `/trends/:id`, `/scrape`, and `**`.
  - `appConfig` with `provideHttpClient(withFetch(), withInterceptors([apiErrorInterceptor]))`.
  - Global tokens and shared classes in `src/styles.css`.
  - `/api` development proxy to `http://localhost:8080`.

- [ ] **Step 1: Install the font assets**

Run: `npm install @fontsource/fira-code @fontsource/fira-sans`

Expected: both packages appear under `dependencies` and `npm install` exits 0.

- [ ] **Step 2: Write the failing shell tests**

Replace the placeholder `app.spec.ts`.

```ts
import { routes } from './app.routes';

it('renders three primary navigation links', () => {
  const fixture = TestBed.createComponent(App);
  fixture.detectChanges();
  const links = fixture.nativeElement.querySelectorAll('nav a') as NodeListOf<HTMLAnchorElement>;
  expect(links.length).toBe(3);
  expect(Array.from(links).map((link) => link.textContent?.trim())).toEqual([
    'Dashboard',
    'Trends',
    'Scrape status',
  ]);
  expect(Array.from(links).map((link) => link.getAttribute('href'))).toEqual([
    '/dashboard',
    '/trends',
    '/scrape',
  ]);
});

it('starts with a skip link that targets the main content', () => {
  const fixture = TestBed.createComponent(App);
  fixture.detectChanges();
  const firstLink = fixture.nativeElement.querySelector('a') as HTMLAnchorElement;
  expect(firstLink.textContent).toContain('Skip to content');
  expect(firstLink.getAttribute('href')).toBe('#main');
  expect(fixture.nativeElement.querySelector('main#main')).not.toBeNull();
});

it('marks the active route with aria-current', async () => {
  const router = TestBed.inject(Router);
  await router.navigateByUrl('/trends');
  const fixture = TestBed.createComponent(App);
  fixture.detectChanges();
  await fixture.whenStable();
  const active = fixture.nativeElement.querySelector('nav a[aria-current="page"]') as HTMLAnchorElement;
  expect(active.getAttribute('href')).toBe('/trends');
});

it('defines the feature routes and titles', () => {
  expect(routes.map((route) => route.path)).toEqual([
    '',
    'dashboard',
    'trends',
    'trends/:id',
    'scrape',
    '**',
  ]);
  expect(routes.find((route) => route.path === 'dashboard')?.title).toBe('Dashboard | AI Research Agent');
  expect(routes.find((route) => route.path === 'trends')?.title).toBe('Trends | AI Research Agent');
  expect(routes.find((route) => route.path === 'trends/:id')?.title).toBe('Trend | AI Research Agent');
  expect(routes.find((route) => route.path === 'scrape')?.title).toBe('Scrape status | AI Research Agent');
});
```

Configure the first three tests with `provideRouter([{ path: 'trends', component: StubPage }])`.
The `App` component is standalone and imports `RouterLink`, `RouterLinkActive`, `RouterOutlet`, and `Icon`.

- [ ] **Step 3: Run the tests to verify they fail**

Run: `npm test -- --watch=false --filter "App"`
Expected: FAIL because the shell still renders the placeholder title and the routes are empty.

- [ ] **Step 4: Implement the app shell**

Replace the placeholder template with a skip link, a sidebar, and a main region.
The sidebar contains the product name `AI Research` and a `Research ops` caption.
Navigation uses three anchors with the icons `dashboard`, `trends`, and `activity`.
Use `routerLink`, `routerLinkActive`, and `ariaCurrentWhenActive="page"`.
The main region is `main#main` with `tabindex="-1"` and a `<router-outlet />`.
Keep the active link visually distinct with an accent left border and a muted background.
Collapse to a 64px icon rail at 1024px and below.
Switch to a compact top bar with horizontal navigation at 768px and below.
Do not add a fixed bottom navigation.
Do not introduce page-level horizontal scrolling.

- [ ] **Step 5: Implement routes and providers**

Define the six routes exactly as the shell test expects.
Lazy load every feature page with `loadComponent` and a dynamic import.
Set the titles exactly as asserted.
`appConfig` keeps `provideBrowserGlobalErrorListeners()` and adds `provideRouter(routes)` and `provideHttpClient(withFetch(), withInterceptors([apiErrorInterceptor]))`.
Update `src/index.html` to `<title>AI Research Agent</title>`.

- [ ] **Step 6: Implement the design tokens and global styles**

Copy the token values from the design system into `src/styles.css`.
Include background, card, muted, foreground, muted foreground, border, accent, on-accent, destructive, ring, platform colors, radius, spacing, font families, and `color-scheme: dark`.
Define the base reset, body background and typography, heading font, anchor colors, and visible focus ring.
Define the shared classes used by the components: `.btn` variants, `.panel`, `.table-wrap`, `.table`, `.select`, `.field`, `.stat-tile`, `.platform-badge`, `.signal-bar`, `.page-header`, `.pagination`, `.state`, `.skeleton`, `.spinner`, and `.link`.
Add a `prefers-reduced-motion: reduce` block that removes non-essential transitions and animations.
Keep global styles free of component-specific layout.

- [ ] **Step 7: Add fonts and the development proxy**

Add the six `@fontsource` CSS files to the `styles` array in `angular.json` before `src/styles.css`.
Create `proxy.conf.json`:

```json
{
  "/api": {
    "target": "http://localhost:8080",
    "secure": false,
    "changeOrigin": true,
    "timeout": 300000,
    "proxyTimeout": 300000
  }
}
```

Add `"proxyConfig": "proxy.conf.json"` under the `serve` options in `angular.json`.

- [ ] **Step 8: Run the shell test**

Run: `npm test -- --watch=false --filter "App"`
Expected: PASS.

- [ ] **Step 9: Run the full test suite and the production build**

Run: `npm test -- --watch=false`
Expected: every suite passes with no unhandled errors.

Run: `npm run build`
Expected: exit 0, no budget warnings, no budget errors.

- [ ] **Step 10: Commit**

```bash
git add src/app/app.ts src/app/app.html src/app/app.css src/app/app.spec.ts src/app/app.config.ts src/app/app.routes.ts src/styles.css src/index.html angular.json proxy.conf.json package.json package-lock.json
git commit -m "feat: wire the operator console shell and routes"
```

---

### Task 11: Verification, Seed Data, and README

**Files:**
- Modify: `README.md`
- Create: `docs/superpowers/plans/fixtures/phase-4-seed.sql`

**Interfaces:**
- Consumes: the complete running application.
- Produces: a documented local workflow and representative seed data.

- [ ] **Step 1: Add the seed SQL**

Create `docs/superpowers/plans/fixtures/phase-4-seed.sql`.
Insert one analysis, three scraped posts, and three trend topics.
Use external ids `seed-1`, `seed-2`, and `seed-3`.
Point trend `sample_post_ids` at the seeded external ids so related posts resolve.
Use distinct scores, mention counts, categories, platforms, and detected times.
Make one trend older than seven days so the time filter has something to exclude.

```sql
INSERT INTO trend_analysis (id, platform, posts_analysis, analyzed_at, raw_analysis)
VALUES (1, 'REDDIT', 3, now(), 'Seed analysis')
ON CONFLICT (id) DO NOTHING;

INSERT INTO scraped_posts (id, platform, external_id, title, url, author, score, comment_count, sub_reddit, content, posted_at, scraped_at)
VALUES
  (1, 'REDDIT', 'seed-1', 'Open source agent frameworks are maturing', 'https://example.com/seed-1', 'analyst', 420, 38, 'MachineLearning', 'A seeded post about agent frameworks.', now() - interval '2 hours', now()),
  (2, 'HACKERNEWS', 'seed-2', 'A practical guide to local model evaluation', 'https://example.com/seed-2', 'hn_user', 210, 19, NULL, 'A seeded post about evaluation.', now() - interval '1 day', now()),
  (3, 'PRODUCTHUNT', 'seed-3', 'New research workflow tool launches', 'https://example.com/seed-3', 'maker', 95, 7, NULL, 'A seeded launch post.', now() - interval '3 days', now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO trend_topics (id, topic, summary, category, mention_count, trend_score, primary_platform, detected_at, reasoning, analysis_id, sample_post_ids)
VALUES
  (1, 'Open source agent frameworks are maturing', 'Teams are consolidating around a small set of agent frameworks.', 'AI', 12, 0.92, 'REDDIT', now() - interval '2 hours', 'The reasoning behind the seeded trend.', 1, 'seed-1,seed-2'),
  (2, 'Local model evaluation is getting practical', 'Evaluation tooling is moving from demos to daily workflows.', 'Tooling', 7, 0.71, 'HACKERNEWS', now() - interval '1 day', 'The reasoning behind the second seeded trend.', 1, 'seed-2'),
  (3, 'Research workflow launches', 'New products are targeting research teams.', 'Product', 3, 0.42, 'PRODUCTHUNT', now() - interval '9 days', 'The reasoning behind the third seeded trend.', 1, 'seed-3')
ON CONFLICT (id) DO NOTHING;

SELECT setval('trend_analysis_id_seq', (SELECT MAX(id) FROM trend_analysis));
SELECT setval('scraped_posts_id_seq', (SELECT MAX(id) FROM scraped_posts));
SELECT setval('trend_topics_id_seq', (SELECT MAX(id) FROM trend_topics));
```

The backend derives `signalPercent` from `trendScore`, so the seed stores only `trend_score`.

- [ ] **Step 2: Update the README**

Add a frontend section with the local workflow.
Document `npm install`, `npm start`, and the `:4200` URL.
Document that `/api` is proxied to `http://localhost:8080`.
Document the two frontend gates.
Document that tests do not need the backend.
Keep the existing Maven instructions intact.

- [ ] **Step 3: Run the full automated gates**

Run: `npm test -- --watch=false`
Expected: PASS.

Run: `npm run build`
Expected: PASS with no budget warnings.

- [ ] **Step 4: Start the backend and seed data**

Start Postgres:

```powershell
docker run --name ai-research-agent-postgres -e POSTGRES_DB=ai_research_agent -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:17-alpine
```

Start the backend from the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

Load the seed:

```powershell
Get-Content docs\superpowers\plans\fixtures\phase-4-seed.sql | docker exec -i ai-research-agent-postgres psql -U postgres -d ai_research_agent
```

- [ ] **Step 5: Start the frontend and check the proxy**

Run: `npm start`

Open `http://localhost:4200`.
Confirm that the dashboard loads stats and trends and that no request uses an absolute backend URL.

Run: `Invoke-RestMethod http://localhost:4200/api/stats`
Expected: the same JSON shape as `GET http://localhost:8080/api/stats`.

- [ ] **Step 6: Perform the browser pass**

Check `/dashboard`, `/trends`, `/trends/1`, and `/scrape` at 1440px, 1024px, 768px, and 375px.
Confirm that the sidebar collapses, tables scroll inside their wrappers, and no page has horizontal scroll.
Confirm that trend filters update the URL and survive a reload.
Confirm that pagination changes the URL and the rows.
Confirm that a trend detail shows reasoning and related posts and that external links open a new tab.
Confirm that a nonexistent trend id shows the not-found state.
Confirm that keyboard Tab order starts at the skip link and that every control has a visible focus ring.
Confirm that the empty states appear when the tables are empty.
Confirm that reduced motion removes non-essential transitions.
Fix any visual defects found before claiming the phase complete.

- [ ] **Step 7: Trigger a run cycle only when configured**

If `OPENAI_API_KEY` is configured, click Run research cycle.
Confirm the button enters the running state, the elapsed counter advances, and a result panel appears.
If no key is configured, do not run real scraping.
Verify the failure path through the component tests and by confirming the error panel state in a mocked test.

- [ ] **Step 8: Commit**

```bash
git add README.md docs/superpowers/plans/fixtures/phase-4-seed.sql
git commit -m "docs: document the dashboard workflow and seed data"
```

---

## Self-Review

**Spec coverage:**

- App shell, sidebar, routes, skip link, and responsive behavior: Task 10.
- Dashboard KPIs, platform bars, top trends, run cycle, and independent errors: Task 6.
- Trends filters, URL state, table, pagination, empty, error, and busy states: Task 7.
- Trend detail summary, reasoning, related posts, 404, and invalid id: Task 8.
- Scrape status cards, last analysis, recent posts, filter, pagination, and run refresh: Task 9.
- Typed models, one HTTP service, interceptor, query defaults, and relative URLs: Task 1.
- Formatting and platform labels: Task 2.
- Signal bars, badges, stat tiles, and icons: Task 3.
- Page header, pagination, empty and error states: Task 4.
- Long-running run-cycle state, elapsed time, result, retry, and double-click protection: Task 5.
- Dark token system, fonts, focus ring, reduced motion, and shared classes: Task 10.
- Proxy, titles, build gates, and manual verification: Tasks 10 and 11.

**Type consistency:**

- `ApiService` method names are used consistently in Tasks 6 through 9.
- `RunCycleService` signal names match the button and panel tests.
- `PageResponse`, `TrendSummary`, `TrendDetail`, `PostSummary`, `StatsResponse`, and `RunCycleResponse` field names match the Java DTOs.
- `formatRelativeTime`, `formatDateTime`, `formatNumber`, and `formatPlatform` are the only formatter names used by pages.

**Review Focus coverage:**

- Missing map keys: Tasks 5, 6, and 9.
- Invalid query values: Tasks 1 and 7.
- Null and invalid timestamps: Tasks 2, 8, and 9.
- Double run and navigation during a run: Task 5.
- 404, invalid id, and empty related posts: Task 8.
