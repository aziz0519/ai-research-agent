# Phase 4: Angular Operator Dashboard

**Date:** 2026-12-05
**Status:** Draft for approval
**Design system:** `design-system/ai-research-agent/MASTER.md` and `design-system/ai-research-agent/tokens.css`

## Intent

Turn the Angular 21 CLI placeholder into the real operator console for this research agent.

The backend contract is ready: stats, paged and filtered trends, trend detail with related posts, paged posts, and a run-cycle trigger.
What is missing is the product surface an operator uses to see what the scraper and the LLM produced, scan trends, inspect the evidence, and start the next research cycle without curl.

The dashboard is an internal tool at `http://localhost:4200`, not a marketing page.
Success means an operator can land on it, understand the current state of the pipeline in a few seconds, and move from a trend headline to its reasoning and source posts without losing context.

## What Success Looks Like

- Opening `http://localhost:4200` shows live stats, per-platform activity, and the top 10 trends.
- The operator can trigger a research cycle and see that it is running, what it produced, and when the data was last refreshed.
- The operator can filter, sort, and page trends, then open a trend to read its summary, reasoning, and related posts.
- The operator can check scrape health, last analysis time, and recent posts per platform.
- The interface works from 375px to 1440px, is fully keyboard operable, and uses a dark operator-console visual language.
- `npm test -- --watch=false` and `npm run build` pass with no network access.

## Screens

The Phase 3 wireframe defines three navigation destinations.
This phase adds a linkable trend detail route below Trends.

```text
+----------------+---------------------------------------------------------+
| AI Research    | Dashboard                         [Refresh] [Run cycle]|
|                |                                                         |
| Dashboard  *   | [Posts scraped] [Active trends] [Total trends] [Last]   |
| Trends         |                                                         |
| Scrape status  | Posts by platform            Top trends                 |
|                | Reddit       ======== 980    #1 Topic name       92%    |
|                | Hacker News  == 210          #2 Topic name       81%    |
|                | Product Hunt = 94            ...                        |
+----------------+---------------------------------------------------------+
```

## Goals

- Replace the CLI placeholder with a real app shell, sidebar navigation, and four routed screens.
- Use the Phase 3 API exactly as designed, with typed models and no entity assumptions.
- Make the dashboard dense, scannable, and fast, following the generated operator-console design system.
- Support loading, empty, error, refreshing, and long-running action states on every screen.
- Keep the frontend testable with mocked HTTP and buildable without a running backend.
- Meet the UI/UX Pro Max accessibility and responsive checklists.

## Non-Goals

- No backend changes, new endpoints, or DTO changes.
- No authentication, user accounts, roles, or saved views.
- No light theme toggle. The operator console is dark-only for now.
- No polling or server push. Refresh is explicit per page.
- No chart library, UI component library, or state management library.
- No free-text search, category filter, or advanced query builder.
- No per-platform scrape controls. The run-cycle button is the only trigger.
- No history, reports, citations, or PDF export. Those are Phase 5.
- No SSR, prerendering, or deployment work.
- No end-to-end browser test framework. Verification uses component tests plus a manual browser pass.

## Anti-Goals

- Hardcoding `http://localhost:8080` in components or services.
- Rendering an unbounded list or bypassing the API's paging.
- Using color alone to communicate platform or signal strength.
- Blocking the entire app behind one loading spinner when one panel fails.
- Using emoji as icons or inventing an icon font.
- Shipping a table that causes page-level horizontal scroll on mobile.
- Making the run-cycle button look idle while a request is still in flight.

## Constraints

- Angular 21.2 with standalone components, signals, and the built-in control flow syntax.
- TypeScript 5.9 and Vitest 4 through the Angular unit-test builder.
- Existing commands remain the gates: `npm test -- --watch=false` and `npm run build`.
- The production build enforces a 4kB warning and 8kB error per component stylesheet.
- The API returns `LocalDateTime` values without an offset, for example `2026-12-02T08:00:00`.
- CORS already allows `http://localhost:4200`, but development should use a proxy and relative `/api` URLs.
- Only `REDDIT` has a scraper today. `HACKERNEWS` and `PRODUCTHUNT` can legitimately return zero posts.
- `TrendDetail.unresolvedRelatedIds` can be non-empty. The UI omits it entirely.
- The run-cycle request performs real network and LLM work and can take a minute or longer.

## Approaches

**A. Handcrafted CSS system on the existing Angular scaffold.**
A small token layer, dense tables, and CSS/SVG bars with no new runtime UI dependencies.
This matches the operator-console direction, keeps the bundle small, and gives full control over density and focus states.

**B. Angular Material plus CDK.**
Ready-made tables, menus, and dialogs, but Material's default look is airy and rounded.
Most of the effort would go into overriding it, and it adds a large dependency for primitives this app barely needs.

**C. Tailwind plus a chart library.**
Fast utility styling and real charts, but the current data has no time series, so charts would mostly be styled bars.
It adds build configuration and dependencies without changing what the screens do.

**Chosen: A.**
The content is numeric, the only charts are horizontal bars, and the app has no UI stack to preserve.
The UI/UX Pro Max design-system search confirmed an app-shell pattern with dense Swiss minimalism, dark tech surfaces, status green, and a Fira Code plus Fira Sans pairing.

## Design System

The design system was generated with the `ui-ux-pro-max` skill at variance 3, motion 3, and density 8.
It is persisted in the repository so later work can reuse the same tokens.

**Pattern:** App Shell with sidebar, filter bar, KPI strip, primary data table, and detail panel.
**Style:** Minimalism and Swiss style, optimized for scan speed, keyboard navigation, and data density.
**Mode:** Dark operator console.

| Role | Value | Token |
| --- | --- | --- |
| Background | `#0F172A` | `--color-background` |
| Card | `#1B2336` | `--color-card` |
| Muted surface | `#272F42` | `--color-muted` |
| Foreground | `#F8FAFC` | `--color-foreground` |
| Muted text | `#94A3B8` | `--color-muted-foreground` |
| Border | `#475569` | `--color-border` |
| Accent and CTA | `#22C55E` | `--color-accent` |
| On accent | `#0F172A` | `--color-on-accent` |
| Destructive | `#EF4444` | `--color-destructive` |
| Focus ring | `#F8FAFC` | `--color-ring` |

**Typography:** Fira Code for headings, labels, and numerals; Fira Sans for body copy.
Fonts are self-hosted through `@fontsource` packages so the app does not depend on Google Fonts at runtime.
This adds asset-only packages, not a UI framework.

**Spacing:** dense 2, 4, 8, 12, 16, 24, and 32px scale from the design tokens.
**Radius:** 4px for controls, 6px for panels, 2px for bars. No pill-shaped cards.
**Motion:** 150 to 250ms opacity, background, and border transitions only.
No scroll reveal, parallax, or layout-shifting hover transforms.
`prefers-reduced-motion: reduce` disables non-essential transitions.

**Icons:** a small curated set of inline SVG icons in the Lucide outline style.
Navigation uses layout-dashboard, trending-up, and activity.
Actions use refresh-cw, play, arrow-left, arrow-up-right, chevron-left, and chevron-right.
Decorative icons get `aria-hidden="true"`; icon-only controls get an accessible name.

**Charts:** horizontal bars rendered with CSS, not a chart library.
Every bar has a visible text label and value.
The bar length reinforces the number; it never carries the meaning alone.

**Platform colors:** Reddit `#F97316`, Hacker News `#F59E0B`, Product Hunt `#A78BFA`.
These are used for dots, badge borders, and bar fills, always next to the platform name.
Platforms with no data use the muted text color.

**Signal bars:** track `--color-muted`, fill `--color-accent`, width `signalPercent`, and the percentage printed beside the bar.
High and low signal values use the same color; only the number and length differ, so the bar is not a quality judgement.

## Information Architecture and Routes

| Path | Component | Purpose |
| --- | --- | --- |
| `/` | redirect | Redirect to `/dashboard`. |
| `/dashboard` | `DashboardPage` | KPIs, platform breakdown, top trends, run cycle. |
| `/trends` | `TrendsPage` | Filterable, sortable, paged trend table. |
| `/trends/:id` | `TrendDetailPage` | Summary, reasoning, related posts. |
| `/scrape` | `ScrapePage` | Scrape health, last analysis, recent posts. |
| `**` | redirect | Redirect to `/dashboard`. |

Each feature route is lazy loaded with `loadComponent`.
The shell loads eagerly.
Each route sets a page title.

## Screen Specifications

### App Shell

A two-column CSS grid on desktop: a 232px sidebar and the main content area.
The sidebar contains the product name, a short "Research ops" caption, and three navigation links with icons.
The active link uses `aria-current="page"`, an accent left border, and a subtle muted background.
A skip link is the first focusable element and targets the main content.
The main area has a maximum readable width of 1440px and 24px desktop padding.

At 1024px and below the sidebar collapses to a 64px icon rail with accessible names and tooltips.
At 768px and below the shell becomes a single column: a compact top bar with the brand, then a horizontal three-item nav, then the content.
There is no fixed bottom navigation and no page-level horizontal scroll.

### Dashboard

The page header shows the title "Dashboard", the last successful refresh time, a refresh icon button with an accessible name, and the primary "Run research cycle" button.

The KPI strip has four tiles:

- Posts scraped: `totalPosts`, formatted with thousands separators.
- Active trends: `activeTrends`, with the caption "Detected in the last 24 hours".
- Total trends: `totalTrends`.
- Last analysis: `lastAnalysisAt` as a relative time with the exact timestamp in the `title` attribute, or "Never".

Below the strip, a two-panel grid:

- **Posts by platform:** one horizontal bar per platform, sorted by count descending, with platform name, count, and percentage of total posts.
  All three platforms appear even when the count is zero.
- **Top trends:** the first 10 results from `/api/trends?size=10&sort=trendScore&direction=desc`.
  Each row shows rank, topic, platform badge, category, signal bar and percentage, and mention count.
  Topic links to `/trends/:id`.

The run-cycle button is disabled and shows a spinner and "Running..." while the request is in flight.
Below the header, a live status line says "Scraping and analyzing. This can take a minute." with an elapsed-seconds counter.
When the request finishes, a result panel lists the scrape count for all three platforms, treating a missing key as 0, then shows the number of analyzed posts and the analysis id when present.
When every platform count is 0, the panel says "No new posts were found."
The dashboard then refreshes stats and top trends.
A run started from Scrape status refreshes stats and the recent posts list instead.
If the run fails, the panel shows the error message and a Retry button.

When there are no trends, the top-trends panel shows an empty state with a "Run research cycle" action.
When stats fail but trends succeed, only the stats area shows its error and retry control.

### Trends

The filter bar contains three native selects:

- Platform: All platforms, Reddit, Hacker News, Product Hunt.
- Time window: All time, Last 24 hours, Last 7 days.
- Sort: Signal, Detected, Mentions.

Filters write to the URL as query parameters so the view is shareable and the back button works.
Changing a filter resets the page to 0.
Direction is always `desc` in the UI.
A "Reset" text button appears when any filter is non-default.

The table columns are Trend, Category, Platform, Mentions, Signal, and Detected.
The Trend cell shows the topic on the first line and a one-line summary preview below it.
The Signal cell shows the bar and the percentage.
The Detected cell shows a relative time with the exact timestamp in the `title` attribute.
Rows have a hover background and the topic is a real link, so keyboard users do not need row-level click handling.
An arrow icon link at the end of each row provides a second, labelled target.

Pagination sits below the table: "1-20 of 23", previous and next buttons, and the current page.
Previous and next are disabled at the ends.
While a new page or filter loads, the table area is marked `aria-busy="true"` and dimmed, but the filter bar stays usable.
An empty result shows "No trends match these filters" and a Reset action.
An error shows the API message and Retry.

### Trend Detail

A back link returns to the Trends list.
The header shows the topic, category and platform badges, detected time, mention count, and a large signal percentage with its bar.

The main column contains the summary and a "Why it is trending" panel with the reasoning text.
The side column repeats the signal, mentions, category, platform, and detected time as a compact definition list.
Below, a "Related posts" section lists each related post with title link, platform, community, author, score, comments, posted time, and scraped time.
Title links open the original post in a new tab with `rel="noopener noreferrer"`, matching Scrape status.
A missing or empty related-post list shows "No related posts were resolved for this trend."
A 404 shows a dedicated "Trend not found" state with a link back to Trends.
The `unresolvedRelatedIds` field is ignored.

### Scrape Status

The page header repeats the refresh and run-cycle controls.

A status strip contains cards for each platform and one for the last analysis.
Each platform card shows the platform name, total post count, and last scraped time or "Never".
The analysis card shows the last analysis time or "Never" and the total trend count.

The recent posts section uses `/api/posts` with `size=20`, `sort=scrapedAt`, and `direction=desc`.
Only `platform` and `page` are user-facing controls, and both are stored in the URL query string.
The page is the same paged table as Trends, with previous and next controls and a Reset action when a platform filter is active.
Changing the platform resets the page to 0.
A successful run cycle refreshes both the status strip and the recent posts list.
Columns are Title, Platform, Community, Score, Comments, Posted, and Scraped.
The title links to the original post in a new tab with `rel="noopener noreferrer"`.
The content preview appears as a one-line subtitle under the title when present.
An empty state explains that no posts have been scraped yet and offers the run-cycle action.

## Shared States

- **Loading:** skeleton lines or a small spinner inside the affected panel, with `aria-busy="true"`; never a full-page blocking spinner.
- **Refreshing:** keep the previous data visible and show a subtle top progress line plus a spin on the refresh icon.
- **Empty:** a short explanation and one primary next action.
- **Error:** the status code, the API message, and a Retry button.
- **Long action:** disabled control, spinner, elapsed time, and a result or error panel.
- **Live region:** run-cycle status and errors use `role="status"` or `role="alert"` so screen readers announce them.

## Data Layer and Contracts

All frontend models live in `src/app/core/api/api.models.ts` and mirror the Phase 3 DTOs.

```ts
type Platform = 'REDDIT' | 'HACKERNEWS' | 'PRODUCTHUNT';
type Since = 'all' | '24h' | '7d';
type TrendSort = 'trendScore' | 'detectedAt' | 'mentionCount';
type PostSort = 'scrapedAt' | 'score' | 'postedAt';
type Direction = 'asc' | 'desc';

interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

interface TrendSummary {
  id: number;
  topic: string;
  summary: string;
  category: string;
  mentionCount: number;
  trendScore: number;
  signalPercent: number;
  primaryPlatform: Platform | null;
  detectedAt: string;
}

interface TrendDetail extends TrendSummary {
  reasoning: string;
  analysisId: number | null;
  relatedPosts: RelatedPost[];
  unresolvedRelatedIds: string[];
}

interface RelatedPost {
  id: number;
  externalId: string;
  platform: Platform;
  title: string;
  url: string;
  author: string;
  score: number;
  commentCount: number;
  subReddit: string;
  postedAt: string;
  scrapedAt: string;
}

interface PostSummary {
  id: number;
  platform: Platform;
  externalId: string;
  title: string;
  url: string;
  author: string;
  score: number;
  commentCount: number;
  subReddit: string;
  contentPreview: string | null;
  postedAt: string;
  scrapedAt: string;
}

interface StatsResponse {
  totalPosts: number;
  postsByPlatform: Record<Platform, number>;
  activeTrends: number;
  totalTrends: number;
  lastAnalysisAt: string | null;
  lastScrapedAtByPlatform: Partial<Record<Platform, string>>;
}

interface RunCycleResponse {
  scrapeResults: Partial<Record<Platform, number>>;
  analyzedPosts: number;
  analysisId: number | null;
}
```

`ApiService` is the only HTTP entry point:

- `getStats(): Observable<StatsResponse>` calls `GET /api/stats`.
- `getTrends(query: TrendQuery): Observable<PageResponse<TrendSummary>>` calls `GET /api/trends`.
- `getTrend(id: number): Observable<TrendDetail>` calls `GET /api/trends/{id}`.
- `getPosts(query: PostQuery): Observable<PageResponse<PostSummary>>` calls `GET /api/posts`.
- `runCycle(): Observable<RunCycleResponse>` calls `POST /api/scrape/run`.

Query objects use optional fields.
`ApiService` builds `HttpParams` and omits `undefined`, `null`, and empty strings.
Defaults are not sent unless the caller sets them, except that list pages explicitly send `page` and `size`.

`provideHttpClient(withFetch())` is added in `app.config.ts`.
A functional `apiErrorInterceptor` turns `HttpErrorResponse` into a typed `ApiRequestError` carrying status, message, and path.
It prefers the backend `ApiError.message`, falls back to a network or generic message, logs the failure once, and rethrows.
Feature components render the message and a retry action; there is no global toast system.

Development uses `proxy.conf.json` to send `/api` to `http://localhost:8080`.
`angular.json` points the serve target at that proxy.
Production assumes a reverse proxy or same-origin deployment for `/api`; no absolute backend URL is compiled into the app.

Date and time values are parsed with `new Date(value)` and exact timestamps are formatted with `Intl.DateTimeFormat`.
Relative times use compact labels with minute, hour, and day thresholds: `now`, `5m ago`, `3h ago`, `2d ago`.
Invalid or missing dates render as "Unknown" instead of `Invalid Date`.
Numbers use `Intl.NumberFormat`.

## Component Architecture

```text
src/app/
  app.ts, app.html, app.css          app shell with sidebar and router outlet
  app.config.ts                      router, HTTP, interceptor
  app.routes.ts                      lazy feature routes
  core/api/
    api.models.ts                    DTO types and query types
    api.service.ts                   typed HTTP methods
    api-error.ts                     ApiRequestError
    api-error.interceptor.ts         error normalization
  core/format/
    format.ts                        dates, relative time, numbers, labels
  shared/
    page-header/                     title, subtitle, action slot
    stat-tile/                       label, value, caption
    signal-bar/                      percentage bar with text
    platform-badge/                  text plus color dot
    pagination/                      range label and prev/next
    empty-state/                     message plus action slot
    error-state/                     message plus retry
    icon/                            inline SVG set
  features/
    dashboard/dashboard.page.ts|html|css
    trends/trends.page.ts|html|css
    trends/trend-detail.page.ts|html|css
    scrape/scrape.page.ts|html|css
```

Feature pages own their request state with signals: `data`, `loading`, `refreshing`, `error`, and `lastUpdated`.
Requests are cancelled or ignored when a newer request supersedes an older one.
Route query parameters are the source of truth for trend filters and page.
The detail page re-fetches when the route id changes.
Shared components are presentational and receive plain inputs.

## Accessibility

- A skip link precedes the sidebar.
- Every interactive control has a visible focus ring using `--color-ring` with a 2px offset.
- Navigation uses real anchors and `aria-current="page"`.
- Filters use native `label` plus `select`, not placeholder-only labels.
- Tables use `caption` or a labelled region, `th scope="col"`, and sort state is visible in the control text.
- Signal and platform meaning are always available as text.
- Icon-only buttons have `aria-label`; decorative icons are `aria-hidden`.
- Loading regions set `aria-busy`; run cycles and errors use live regions.
- Text contrast targets 4.5:1 against the dark surfaces.
- The whole flow is operable with Tab, Shift+Tab, Enter, Space, and the arrow keys native to selects.
- `prefers-reduced-motion` removes transitions and spinners that do not communicate state.

## Responsive Rules

- 1440px: full sidebar, four KPI tiles, two-column dashboard panels, full tables.
- 1024px: icon rail sidebar, two-column KPI grid, stacked dashboard panels.
- 768px: top navigation, single-column dashboard, tables scroll inside their own wrapper.
- 375px: single-column everything, filters stack, pagination wraps, no page-level horizontal scroll.
- Long topic, title, and category strings wrap or clamp with a title tooltip; they never force the grid wider.

## Testing

`ApiService` tests with `provideHttpClientTesting()` verify:

- Each method calls the right URL and HTTP verb.
- Query parameters are included only when set.
- Paging parameters are always sent by list pages.
- The error interceptor preserves the backend message and status.

Feature component tests use mocked `ApiService` observables and verify:

- Dashboard renders KPI values, platform bars, top trends, and the last-updated time.
- Dashboard handles stats failure independently from trends failure.
- Run cycle shows the in-flight state, then the per-platform result summary, and refreshes data.
- Trends renders rows, links topics, and writes filter changes to the router.
- Trends handles empty, loading, error, and paginated states.
- Trend detail renders summary, reasoning, related posts in a new tab, and the not-found state.
- Scrape status renders platform cards, last analysis, recent posts, and run-cycle feedback.
- Scrape status writes platform and page changes to the router, resets the page on a platform change, and refreshes both panels after a run.
- Shell renders three navigation links and marks the active route.
- Keyboard-relevant attributes exist: labels, `aria-current`, `aria-busy`, and live regions.

`format.ts` tests cover relative time thresholds, exact timestamps, number separators, platform labels, and invalid dates.

Tests never call the real backend and never perform scraping or LLM work.
The existing `app.spec.ts` is updated to match the real shell instead of the placeholder title.

## Verification

1. Run `npm test -- --watch=false`.
2. Run `npm run build` and confirm no budget warnings or errors.
3. Start a Postgres container, run the Spring Boot app against it, and seed representative posts, an analysis, and trends with SQL.
4. Start `ng serve` and exercise the dashboard, trends filters and pagination, a trend detail, and the scrape page at 1440px, 1024px, 768px, and 375px.
5. Check keyboard order, focus visibility, empty and error states, and reduced motion.
6. Trigger a real run cycle only when `OPENAI_API_KEY` is configured; otherwise verify that path through component tests and confirm the error state when the backend rejects the call.

## Risks

- The run-cycle request can take a minute or longer. The UI must communicate progress and must not look stuck.
  If the Angular dev proxy times out first, raise or disable its timeout for `/api/scrape/run`.
- `LocalDateTime` has no offset, so the browser treats it as local time.
  This is correct for a local operator tool, but the UI must not claim a timezone it does not know.
- Only Reddit produces new posts. Zero counts for Hacker News and Product Hunt must read as expected, not broken.
- Dark-only styling leaves no light-mode fallback. The token layer makes a future theme possible without rewriting components.
- Self-hosted fonts add asset weight. The initial bundle budget is 1MB and fonts are separate assets, so the risk is low, but the build must be checked.
- The production deployment model for `/api` is unknown. The relative URL plus reverse-proxy assumption is the least coupled choice available.

## What Is Left to the Builder

- Exact shared component input names and whether signals or plain inputs are used internally.
- Whether the detail route uses a resolver or a signal-driven fetch, as long as the id change behavior and states hold.
- The precise skeleton shapes and empty-state copy.
- Whether the dashboard panels use CSS grid or flex at each breakpoint.
- The exact set of font weights imported from `@fontsource`.
- The proxy timeout value for the run-cycle route.
- The distribution of tests between service, shared component, and page tests.
