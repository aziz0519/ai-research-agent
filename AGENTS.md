## Repository: spring-ai-research-agent

### Layout and entrypoints

* The git root is `ai-research-agent/`, not the parent `spring-ai-research-agent/` directory.
* The Spring Boot entrypoint is `com.aziz0519.aiagent.AgentApplication`.
* The main execution flow is `ResearchScheduler` or `POST /api/scrape/run` -> `ScrapingOrchestrator` -> `ScrapedPostRepository` -> `LlmAnalysisService` -> `TrendTopicRepository`.
* Only `RedditScraper` is implemented. `HACKERNEWS` and `PRODUCTHUNT` exist in `Platform` and configuration but have no scraper beans.
* The Angular 21 app lives in `src/app/`, bootstraps from `src/main.ts`, and keeps public assets in `public/`.

### Commands

* Use the Maven wrapper because `mvn` is not on PATH. From `ai-research-agent/`, run `.\mvnw.cmd test`.
* Run one test class with `.\mvnw.cmd -Dtest=LlmAnalysisServiceTest test`.
* Tests use the `test` profile with H2. They need no Postgres server and no real OpenAI key.
* Frontend checks are `npm test -- --watch=false` and `npm run build`.
* There is no lint, formatter, typecheck, or codegen configuration yet. Do not invent lint commands.

### Configuration and environment

* `.env` is loaded as `.properties` and is gitignored. Copy `.env.example` and set `OPENAI_API_KEY` there; never commit the real key.
* Production Postgres defaults to `localhost:5432`. The schema currently uses Hibernate `ddl-auto: update`; Flyway is planned for phase 2.
* OpenAI uses `Authorization: Bearer <key>`, base URL `https://api.openai.com/v1`, and `POST /chat/completions`. Keep the `/v1` base path in provider tests.
* Scheduling is enabled. The default cron is `0 0 */3 * * *`.
* `RedditScraper` reads camelCase `@Value` names. `application-test.properties` mirrors that form with `postsPerSubreddit`.

### API and UI constraints

* `/api/trends` and `/api/scrape` currently return JPA entities directly. DTOs, pagination, and filtering are planned for phase 3.
* CORS allows only `http://localhost:4200` for `/api/**`.
* The Angular 21 scaffold lives in `src/app/` and currently renders the CLI placeholder. Phase 4 should replace it with a real dashboard at `:4200` and use that CORS origin.

### Testing gotchas

* `LlmAnalysisServiceTest` uses MockWebServer with a queued response dispatcher and a base URL containing `/v1`. Extend that test for provider changes instead of calling OpenAI.
* Scraping and `POST /api/scrape/run` perform real network and LLM work. Avoid them in tests or stub their dependencies.
* `TrendTopic.samplePostIds` is a comma-separated string of external IDs, not a reliable relation. Phase 5 should replace it with a real trend-to-post relation.

### Planned phases

* Phase 1 is done: repair the OpenAI request contract and trend parsing.
* Phase 2: add a Flyway baseline and Postgres integration tests.
* Phase 3: add DTOs, pagination, and filtering.
* Phase 4: build the real Angular dashboard on the existing scaffold at `:4200`.
* Phase 5: add history, citations, and reports.
* History should aggregate existing `TrendTopic` rows by a normalized topic key.
* Reports are structured and on-demand only. Do not add a second LLM call or PDF generation.