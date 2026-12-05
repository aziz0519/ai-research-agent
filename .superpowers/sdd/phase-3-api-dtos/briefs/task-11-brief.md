### Task 11: Update repository documentation

**Files:**
- Modify: `AGENTS.md`

**Interfaces:**
- Consumes: the final endpoint list and defaults from Tasks 2 through 6.
- Produces: documentation that matches the shipped contract.

- [ ] **Step 1: Update the API section**

Replace the current API and UI constraints bullets about entity responses with a section that states:

- `GET /api/stats` returns `StatsResponse`.
- `GET /api/trends` returns `PageResponse<TrendSummary>` and accepts `page`, `size`, `platform`, `category`, `since`, `sort`, and `direction`.
- `GET /api/trends/{id}` returns `TrendDetail` with `relatedPosts` and `unresolvedRelatedIds`.
- `GET /api/posts` returns `PageResponse<PostSummary>` and accepts `page`, `size`, `platform`, `since`, `sort`, and `direction`.
- `POST /api/scrape/run` returns `RunCycleResponse`, and `POST /api/scrape/platform/{platform}` returns `List<PostSummary>`.
- `GET /api/trends/latest`, `GET /api/trends/category/{category}`, `GET /api/trends/platform/{platform}`, `GET /api/trends/stats`, and `GET /api/scrape/posts` are gone.
- DTOs live in `com.aziz0519.aiagent.dto`, mappers in `com.aziz0519.aiagent.mapper`, and entities are never serialized.
- Paging defaults to `page=0` and `size=20`, rejects negative pages, and clamps size to `1..100`.
- Time filters are `all`, `24h`, and `7d`.
- Errors use the `ApiError` shape with `timestamp`, `status`, `error`, `message`, and `path`.
- `spring.jpa.open-in-view` is `false`, so mapping happens inside transactional services.
- The LLM prompt includes `id=<externalId>` per post and the system prompt requires `relatedPostIds` to be copied from those ids.

Update the `TrendTopic.samplePostIds` gotcha to say Phase 3 resolves ids against `scraped_posts.external_id` and Phase 5 will replace the string with a relation.

- [ ] **Step 2: Update the phase list**

Change the Phase 3 line to `Phase 3 is done: DTOs, pagination, filtering, and trend detail.`

- [ ] **Step 3: Check the Markdown rules**

Confirm every sentence is on its own line and the file contains no em dash.

- [ ] **Step 4: Commit**

```bash
git add AGENTS.md
git commit -m "docs: document the phase 3 API contract"
```

