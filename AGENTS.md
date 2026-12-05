## Repository: spring-ai-research-agent

### Layout and entrypoints

* The git root is `ai-research-agent/`, not the parent `spring-ai-research-agent/` directory.
* The Spring Boot entrypoint is `com.aziz0519.aiagent.AgentApplication`.
* The main execution flow is `ResearchScheduler` or `POST /api/scrape/run` -> `ScrapingOrchestrator` -> `ScrapedPostRepository` -> `LlmAnalysisService` -> `TrendTopicRepository`.
* Only `RedditScraper` is implemented.
  `HACKERNEWS` and `PRODUCTHUNT` exist in `Platform` and configuration but have no scraper beans.
* The Angular 21 app lives in `src/app/`, bootstraps from `src/main.ts`, and keeps public assets in `public/`.

### Commands

* Use the Maven wrapper because `mvn` is not on PATH.
  From `ai-research-agent/`, run `.\mvnw.cmd test` for the fast, Docker-free suite.
* `.\mvnw.cmd test` runs the H2-backed tests through Surefire.
  It needs no Docker, no Postgres server, and no real OpenAI key.
* `.\mvnw.cmd verify` also runs the Postgres `*IT` integration tests through Testcontainers, so Docker must be running.
  Budget roughly 30 seconds per IT class because each one starts its own container and Spring context.
* CI (`.github/workflows/maven.yml`) runs `mvn -B verify` on pushes and pull requests to `main`, so the Postgres integration tests run in automation.
* Run one unit test class with `.\mvnw.cmd -Dtest=LlmAnalysisServiceTest test`.
* Run one integration test class with `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`.
  Quote the property in PowerShell.
* Frontend checks are `npm test -- --watch=false` and `npm run build`.
* There is no lint, formatter, typecheck, or codegen configuration yet.
  Do not invent lint commands.

### Configuration and environment

* `.env` is loaded as `.properties` and is gitignored.
  Copy `.env.example` and set `OPENAI_API_KEY` there; never commit the real key.
* Production Postgres defaults to `localhost:5432`.
  Flyway owns the schema, production uses `spring.jpa.hibernate.ddl-auto: validate`, and migrations live in `src/main/resources/db/migration`.
* `V1__baseline.sql` was generated from Hibernate's real Postgres DDL.
  The Postgres integration tests boot with `ddl-auto: validate`, so drift in tables, columns, and column types or lengths fails the build.
  `validate` does not check nullability, unique constraints, foreign keys, CHECK constraints, or indexes, so `FlywayMigrationIT` asserts the unique constraint and the `analysis_id` foreign key directly.
  Adding a `Platform` value needs a migration that recreates the CHECK constraint, because `validate` will not catch that drift.
* `spring.flyway.baseline-on-migrate: true` with `baseline-version: 1` lets a database previously created by Hibernate adopt Flyway without replaying `V1`.
  It is only needed until every environment has Flyway history; after that, remove it so a half-initialized schema cannot be baselined silently.
* OpenAI uses `Authorization: Bearer <key>`, base URL `https://api.openai.com/v1`, and `POST /chat/completions`.
  Keep the `/v1` base path in provider tests.
* Scheduling is enabled in production.
  The default cron is `0 0 */3 * * *`.
* `RedditScraper` reads exact camelCase `@Value` names.
  `application.yml` supplies `scraping.reddit.subreddits` as a comma-separated scalar and `scraping.reddit.postsPerSubreddit` as a number, so a YAML list or a kebab-case key breaks startup.

### API and UI constraints

* `GET /api/stats` returns `StatsResponse`.
* `GET /api/trends` returns `PageResponse<TrendSummary>` and accepts `page`, `size`, `platform`, `category`, `since`, `sort`, and `direction`.
* `GET /api/trends/{id}` returns `TrendDetail` with `relatedPosts` and `unresolvedRelatedIds`.
* `GET /api/posts` returns `PageResponse<PostSummary>` and accepts `page`, `size`, `platform`, `since`, `sort`, and `direction`.
* `POST /api/scrape/run` returns `RunCycleResponse`.
* `POST /api/scrape/platform/{platform}` returns `List<PostSummary>`.
* The removed routes are `GET /api/trends/latest`, `GET /api/trends/category/{category}`, `GET /api/trends/platform/{platform}`, `GET /api/trends/stats`, and `GET /api/scrape/posts`.
* DTOs live in `com.aziz0519.aiagent.dto`, mappers in `com.aziz0519.aiagent.mapper`, and entities are never serialized.
* Paging defaults to `page=0` and `size=20`, rejects negative pages, and clamps size to `1..100`.
* Time filters are `all`, `24h`, and `7d`.
* Trend sorts are `trendScore`, `detectedAt`, and `mentionCount`; post sorts are `scrapedAt`, `score`, and `postedAt`.
* Both lists break sort ties on `id` descending.
* `GlobalExceptionHandler` returns `ApiError` with `timestamp`, `status`, `error`, `message`, and `path` for `BadRequestException`, `MethodArgumentTypeMismatchException`, and `ResourceNotFoundException`. Other errors are outside this guarantee.
* `spring.jpa.open-in-view` is `false`. Entity mapping generally happens inside transactional services.
  As an exception, `ScrapeController.scrapePlatform` calls `PostMapper.toSummary` after `ScrapingOrchestrator.scrapePlatform` returns, outside a transactional service. Do not rely on lazy associations in this path.
* The LLM prompt includes `id=<externalId>` per post, and the system prompt requires `relatedPostIds` to be copied from those ids.
* CORS allows only `http://localhost:4200` for `/api/**`.
* The Angular 21 scaffold lives in `src/app/` and currently renders the CLI placeholder.
  Phase 4 should replace it with a real dashboard at `:4200` and use that CORS origin.

### Testing gotchas

* `LlmAnalysisServiceTest` uses MockWebServer with a queued response dispatcher and a base URL containing `/v1`.
  Extend that test for provider changes instead of calling OpenAI.
* Scraping and `POST /api/scrape/run` perform real network and LLM work.
  Avoid them in tests or stub their dependencies.
* Postgres `*IT` classes use Testcontainers 2.0.5 with `postgres:17-alpine` through `@ServiceConnection`, so they never need a manually started Postgres server.
* The Postgres profile is `src/test/resources/application-postgres-test.properties`.
  It enables Flyway and uses `ddl-auto: validate`, while the `test` profile keeps H2 with `create-drop` and disables Flyway.
* Both test profiles set `scraping.cron=-` so `ResearchScheduler` never fires during a test run.
  `AiResearchAgentApplicationTests` and `PostgresContextIT` assert that no scheduled tasks exist, because a cron fire would scrape and call the LLM.
* `TrendTopic.samplePostIds` is a comma-separated string of external IDs, not a reliable relation.
  Phase 3 resolves those ids against `scraped_posts.external_id`, and Phase 5 should replace the string with a real trend-to-post relation.

### Planned phases

* Phase 1 is done: repair the OpenAI request contract and trend parsing.
* Phase 2 is done: Flyway baseline, Postgres integration tests, and production property alignment.
* Phase 3 is done: DTOs, pagination, filtering, and trend detail.
* Phase 4: build the real Angular dashboard on the existing scaffold at `:4200`.
* Phase 5: add history, citations, and reports.
* History should aggregate existing `TrendTopic` rows by a normalized topic key.
* Reports are structured and on-demand only.
  Do not add a second LLM call or PDF generation.
