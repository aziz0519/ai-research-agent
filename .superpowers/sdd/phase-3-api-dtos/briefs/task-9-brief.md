### Task 9: Postgres coverage for the new queries

**Files:**
- Modify: `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`

**Interfaces:**
- Consumes: `TrendTopicRepository.search`, `ScrapedPostRepository.search`, `countByPlatform`, `findLastScrapedAtByPlatform`, `findByExternalIdIn`.
- Produces: Postgres coverage for nullable filters, sorting, tie-breaks, and platform counts.

- [ ] **Step 1: Write the failing tests**

Add these tests to `PostgresRepositoryIT`:
```java
@Test
void trendSearchFiltersByPlatformCategoryAndDetectedAt() {
    TrendTopic reddit = topicRepository.saveAndFlush(trend("reddit", Platform.REDDIT, "DevTools", 0.9));
    TrendTopic hacker = topicRepository.saveAndFlush(trend("hacker", Platform.HACKERNEWS, "DevTools", 0.8));
    TrendTopic old = topicRepository.saveAndFlush(trend("old", Platform.REDDIT, "Security", 0.95));
    setDetectedAt(reddit, LocalDateTime.of(2026, 12, 2, 6, 0));
    setDetectedAt(hacker, LocalDateTime.of(2026, 12, 2, 5, 0));
    setDetectedAt(old, LocalDateTime.of(2026, 11, 1, 6, 0));
    entityManager.clear();

    var page = topicRepository.search(
        Platform.REDDIT, "DevTools", LocalDateTime.of(2026, 12, 1, 0, 0),
        PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "trendScore")
            .and(Sort.by(Sort.Direction.DESC, "id"))));

    assertThat(page.getContent()).extracting(TrendTopic::getTopic).containsExactly("reddit");
    assertThat(page.getTotalElements()).isEqualTo(1);
}

@Test
void trendSearchShowsNullPlatformOnlyWithoutFilter() {
    TrendTopic unknown = topicRepository.saveAndFlush(trend("unknown", null, "Other", 0.5));
    entityManager.clear();

    var unfiltered = topicRepository.search(
        null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));
    var filtered = topicRepository.search(
        Platform.REDDIT, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")));

    assertThat(unfiltered.getContent()).extracting(TrendTopic::getId).contains(unknown.getId());
    assertThat(filtered.getContent()).isEmpty();
}

@Test
void postSearchFiltersAndPagesDeterministically() {
    ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
    ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
    ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));
    setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
    setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
    setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
    entityManager.clear();

    var first = postRepository.search(
        Platform.REDDIT, LocalDateTime.of(2026, 1, 1, 12, 0),
        PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "scrapedAt")
            .and(Sort.by(Sort.Direction.DESC, "id"))));

    assertThat(first.getContent()).extracting(ScrapedPost::getExternalId).containsExactly("b");
    assertThat(first.getTotalElements()).isEqualTo(1);
    assertThat(first.getTotalPages()).isEqualTo(1);
}

@Test
void lastScrapedAtGroupsByPlatform() {
    ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
    ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
    ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));
    setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
    setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
    setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
    entityManager.clear();

    assertThat(postRepository.findLastScrapedAtByPlatform())
        .extracting(ScrapedPostRepository.PlatformLastScraped::getPlatform,
            ScrapedPostRepository.PlatformLastScraped::getLastScrapedAt)
        .containsExactlyInAnyOrder(
            tuple(Platform.REDDIT, LocalDateTime.of(2026, 1, 2, 0, 0)),
            tuple(Platform.HACKERNEWS, LocalDateTime.of(2026, 1, 3, 0, 0)));
}

@Test
void findByExternalIdInReturnsRowsAcrossPlatforms() {
    postRepository.saveAndFlush(post("shared", Platform.REDDIT, 5));
    postRepository.saveAndFlush(post("shared", Platform.HACKERNEWS, 7));
    postRepository.saveAndFlush(post("other", Platform.REDDIT, 9));
    entityManager.clear();

    assertThat(postRepository.findByExternalIdIn(List.of("shared")))
        .extracting(ScrapedPost::getExternalId)
        .containsExactly("shared", "shared");
}
```

Add these helpers:

```java
private TrendTopic trend(String topic, Platform platform, String category, double score) {
    return TrendTopic.builder()
        .topic(topic).primaryPlatform(platform).category(category)
        .trendScore(score).mentionCount(2)
        .build();
}

private void setDetectedAt(TrendTopic topic, LocalDateTime detectedAt) {
    entityManager.createQuery(
            "update TrendTopic t set t.detectedAt = :detectedAt where t.id = :id")
        .setParameter("detectedAt", detectedAt)
        .setParameter("id", topic.getId())
        .executeUpdate();
}
```

Add the imports `org.springframework.data.domain.PageRequest`, `org.springframework.data.domain.Sort`, and `static org.assertj.core.api.Assertions.tuple`.

- [ ] **Step 2: Run the integration tests**

Start Docker Desktop first.
Run: `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`

Expected: `BUILD SUCCESS` when the queries from Tasks 3 through 5 are correct.
If a test fails, the failure names the query to fix in Step 3.

- [ ] **Step 3: Fix any Postgres-only query problems**

Keep the JPQL from Tasks 3 and 5.
If Postgres rejects a nullable typed parameter, keep the same method signature and add an explicit cast in the JPQL rather than splitting the query into several methods.
Do not change the H2 path.

- [ ] **Step 4: Run the integration tests to verify they pass**

Run: `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit**

```bash
git add src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java
# Also stage any files changed in Step 3.
git add -u -- src/main/java/com/aziz0519/aiagent/repository/
git commit -m "test: cover paged and filtered repositories on Postgres"
