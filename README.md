# AI Research Agent

A Spring Boot scraper and LLM analyzer for Reddit, Hacker News, and Product Hunt, with an Angular operator console for browsing the results.

## Backend

The backend is a Spring Boot service that scrapes posts, analyzes them with OpenAI, and stores the resulting trends in Postgres.

### Configuration

Copy `.env.example` to `.env` and set `OPENAI_API_KEY`.
The `.env` file is gitignored, so never commit the real key.
Production Postgres defaults to `localhost:5432`.
Flyway owns the schema, and migrations live in `src/main/resources/db/migration`.
Scraping runs on a schedule, with the default cron in `application.yml`.
Only the Reddit scraper is implemented.
Hacker News and Product Hunt exist in the platform enum and configuration but have no scraper beans yet.

### Run

Start Postgres, then run the application from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080`.

### Test

Use the Maven wrapper because `mvn` is not on `PATH`.

```powershell
.\mvnw.cmd test
```

This runs the H2-backed tests and needs no Docker, no Postgres server, and no real OpenAI key.

```powershell
.\mvnw.cmd verify
```

This also runs the Postgres integration tests through Testcontainers, so Docker must be running.

## Frontend

The dashboard is an Angular 21 standalone application in `src/app/`.
It talks to the backend through relative `/api` URLs and never hardcodes the backend origin.

### Install and run

```powershell
npm install
npm start
```

Open `http://localhost:4200`.
The dev server proxies `/api` to `http://localhost:8080` using `proxy.conf.json`, so the Angular app and the API must both be running.
The proxy timeout is set to five minutes because a research cycle can be slow.

### Test and build

```powershell
npm test -- --watch=false
npm run build
```

The test suite mocks the HTTP layer and does not need the backend or the database.
The build writes the production bundle to `dist/ai-research-agent`.

### Seed data for local checks

The dashboard looks empty on a fresh database.
Load representative data after the schema exists:

```powershell
Get-Content docs\superpowers\plans\fixtures\phase-4-seed.sql | docker exec -i ai-research-agent-postgres psql -U postgres -d ai_research_agent
```

The seed inserts three posts, three trends, and one analysis.
One trend is older than seven days so the time filter has something to exclude.

### Routes

- `/dashboard` shows live stats, per-platform activity, the top trends, and the run-cycle controls.
- `/trends` lists trends with platform, time, sort, and pagination controls kept in the URL.
- `/trends/:id` shows one trend's reasoning and related source posts.
- `/scrape` shows the scraper status and the recent posts table.

## License

No license file is present.
