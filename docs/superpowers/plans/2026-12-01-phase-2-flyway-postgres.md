# Phase 2 Flyway and Postgres Integration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make Flyway the schema authority and prove the schema with Postgres integration tests.

**Architecture:** Generate a `V1__baseline.sql` from Hibernate's real Postgres DDL, let Flyway own the schema, and switch production to `ddl-auto: validate`.
The H2 `test` profile keeps `create-drop` and disables Flyway, while a new `postgres-test` profile runs Testcontainers-backed `*IT` classes during Maven Failsafe.

**Tech Stack:** Spring Boot 4.0.6, Java 17, Flyway 11.14.1, Testcontainers 2.0.5, PostgreSQL 17, Maven Failsafe 3.5.5, JUnit 5, AssertJ.

**Spec:** `docs/superpowers/specs/2026-12-01-phase-2-flyway-postgres-design.md`

## Global Constraints

- The Java target stays at 17.
- Spring Boot 4.0.6 manages Flyway 11.14.1 and Testcontainers 2.0.5, so do not pin those versions.
- `.\mvnw.cmd test` must stay Docker-free and keep using H2 with `create-drop`.
- `.\mvnw.cmd verify` runs the Postgres `*IT` classes and requires Docker.
- Do not change entity mappings in this phase.
- Use the `postgres:17-alpine` image.
- Never use em dashes.
- In Markdown files, put each full sentence on its own physical line.

## Review Focus

- A pre-existing non-empty database without Flyway history must adopt the baseline at version 1 without replaying `V1`.
- The entity model and `V1` must agree; `ddl-auto: validate` must fail on drift.
- Duplicate `(platform, external_id)` rows must be rejected, while the same external ID on another platform must be allowed.
- TEXT fields must accept values longer than 255 characters.
- Enum and lazy `@ManyToOne` mappings must survive a real Postgres round trip.

---

### Task 1: Add Flyway, generate the baseline, and validate the schema

**Files:**
- Modify: `pom.xml`
- Create: `src/main/resources/db/migration/V1__baseline.sql`
- Modify: `src/main/resources/application.yml`
- Modify: `src/test/resources/application-test.properties`
- Create: `src/test/resources/application-postgres-test.properties`
- Create: `src/test/java/com/aziz0519/aiagent/integration/PostgresContextIT.java`
- Temporary create and delete: `src/test/java/com/aziz0519/aiagent/integration/BaselineDdlGeneratorTest.java`

**Interfaces:**
- Consumes: the existing `ScrapedPost`, `TrendTopic`, and `TrendAnalysis` entities.
- Produces: a Flyway-managed schema at `classpath:db/migration`, a `postgres-test` profile, and the Testcontainers pattern used by Tasks 2 and 3.

- [ ] **Step 1: Write the failing context test**

Create `PostgresContextIT` with this shape:

```java
package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest
@ActiveProfiles("postgres-test")
class PostgresContextIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void contextLoadsWithSchemaValidatedByHibernate() {
        assertThat(jdbc.queryForObject(
                "select count(*) from flyway_schema_history where version = '1' and success",
                Integer.class))
            .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.tables "
                    + "where table_schema = 'public' "
                    + "and table_name in ('scraped_posts','trend_topics','trend_analysis')",
                Integer.class))
            .isEqualTo(3);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `.\mvnw.cmd -Dit.test=PostgresContextIT verify`

Expected: FAIL with compilation errors for `ServiceConnection`, `PostgreSQLContainer`, or the missing `postgres-test` profile.

- [ ] **Step 3: Add dependencies and the Failsafe plugin**

Add these dependencies to `pom.xml`:

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-testcontainers</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers-postgresql</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers-junit-jupiter</artifactId>
    <scope>test</scope>
</dependency>
```

Add this plugin next to the existing Maven compiler plugin:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-failsafe-plugin</artifactId>
    <executions>
        <execution>
            <goals>
                <goal>integration-test</goal>
                <goal>verify</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

- [ ] **Step 4: Create the Postgres test profile and disable Flyway for H2**

Create `src/test/resources/application-postgres-test.properties`:

```properties
spring.jpa.hibernate.ddl-auto=validate
spring.flyway.enabled=true
spring.task.scheduling.enabled=false
proxy.enabled=false
logging.level.com.aziz0519=INFO
```

Add this line to `src/test/resources/application-test.properties`:

```properties
spring.flyway.enabled=false
```

- [ ] **Step 5: Generate the baseline DDL from Hibernate**

Create the temporary `BaselineDdlGeneratorTest`:

```java
package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create",
    "spring.task.scheduling.enabled=false"
})
@ActiveProfiles("postgres-test")
class BaselineDdlGeneratorTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void dumpHibernateSchema() throws Exception {
        var result = POSTGRES.execInContainer(
            "env", "PGPASSWORD=" + POSTGRES.getPassword(),
            "pg_dump", "-U", POSTGRES.getUsername(), "-d", POSTGRES.getDatabaseName(),
            "--schema-only", "--no-owner", "--no-privileges");
        assertThat(result.getExitCode()).isZero();
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target", "generated-schema.sql"), result.getStdout());
    }
}
```

Run: `.\mvnw.cmd -Dtest=BaselineDdlGeneratorTest test`

Expected: PASS and `target/generated-schema.sql` exists.

- [ ] **Step 6: Author `V1__baseline.sql` from the dump**

Create `src/main/resources/db/migration/V1__baseline.sql` from `target/generated-schema.sql`:

- Remove `SET` statements and `SELECT pg_catalog.set_config(...)` lines.
- Remove SQL comments.
- Remove every `public.` schema qualifier.
- Keep every `CREATE TABLE`, `ALTER TABLE`, `CREATE INDEX`, identity clause, `UNIQUE` constraint, `CHECK` constraint, and foreign key.

The result must contain `scraped_posts`, `trend_topics`, and `trend_analysis`, with a unique rule over `(platform, external_id)` and a foreign key from `trend_topics.analysis_id` to `trend_analysis.id`.

- [ ] **Step 7: Delete the temporary generator test**

Delete `src/test/java/com/aziz0519/aiagent/integration/BaselineDdlGeneratorTest.java` and leave no reference to it.

- [ ] **Step 8: Switch production to Flyway and validation**

In `src/main/resources/application.yml`, change the JPA setting and add Flyway settings:

```yaml
  jpa:
    hibernate:
      ddl-auto: validate

  flyway:
    baseline-on-migrate: true
    baseline-version: 1
```

Keep the existing `show-sql`, `properties`, and `database` settings.

- [ ] **Step 9: Run the context test to verify the baseline**

Run: `.\mvnw.cmd -Dit.test=PostgresContextIT verify`

Expected: PASS, including Flyway applying `V1` and Hibernate validating the schema.

- [ ] **Step 10: Verify the Docker-free unit suite**

Run: `.\mvnw.cmd test`

Expected: PASS with the existing H2 tests and no Docker dependency.

- [ ] **Step 11: Commit**

```bash
git add pom.xml src/main/resources/db/migration/V1__baseline.sql src/main/resources/application.yml src/test/resources/application-test.properties src/test/resources/application-postgres-test.properties src/test/java/com/aziz0519/aiagent/integration/PostgresContextIT.java docs/superpowers
git commit -m "feat: add flyway baseline and postgres test infrastructure"
```

---

### Task 2: Cover migration and baseline adoption

**Files:**
- Create: `src/test/java/com/aziz0519/aiagent/integration/FlywayMigrationIT.java`

**Interfaces:**
- Consumes: `V1__baseline.sql` and the Testcontainers pattern from Task 1.
- Produces: no production interfaces.

- [ ] **Step 1: Write the migration tests**

Create `FlywayMigrationIT` with two tests.

```java
@Testcontainers
class FlywayMigrationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void appliesBaselineToCleanDatabase() throws Exception {
        Flyway flyway = Flyway.configure()
            .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
            .locations("classpath:db/migration")
            .load();

        MigrateResult result = flyway.migrate();

        assertThat(result.migrationsExecuted).isEqualTo(1);
        assertThat(count("select count(*) from flyway_schema_history "
            + "where version = '1' and type = 'SQL' and success")).isEqualTo(1);
        assertThat(count("select count(*) from information_schema.tables "
            + "where table_schema = 'public' "
            + "and table_name in ('scraped_posts','trend_topics','trend_analysis')")).isEqualTo(3);
        assertThat(count("select count(*) from pg_indexes "
            + "where schemaname = 'public' and tablename = 'scraped_posts' "
            + "and indexdef ilike '%unique%' and indexdef ilike '%platform%' "
            + "and indexdef ilike '%external_id%'")).isEqualTo(1);
        assertThat(count("select count(*) from pg_constraint c "
            + "join pg_class t on t.oid = c.conrelid "
            + "join pg_namespace n on n.oid = t.relnamespace "
            + "where n.nspname = 'public' and t.relname = 'trend_topics' "
            + "and c.contype = 'f' "
            + "and pg_get_constraintdef(c.oid) ilike '%analysis_id%'")).isEqualTo(1);
    }

    @Test
    void adoptsExistingSchemaAtBaselineVersion() throws Exception {
        try (Connection connection = connection();
             Statement statement = connection.createStatement()) {
            statement.execute("create schema adoption");
            statement.execute("create table adoption.existing_table (id int)");
        }

        Flyway flyway = Flyway.configure()
            .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
            .schemas("adoption")
            .defaultSchema("adoption")
            .baselineOnMigrate(true)
            .baselineVersion("1")
            .locations("classpath:db/migration")
            .load();

        MigrateResult result = flyway.migrate();

        assertThat(result.migrationsExecuted).isZero();
        assertThat(count("select count(*) from adoption.flyway_schema_history "
            + "where version = '1' and type = 'BASELINE' and success")).isEqualTo(1);
        assertThat(string("select to_regclass('adoption.scraped_posts')::text")).isNull();
        assertThat(string("select to_regclass('adoption.existing_table')::text")).isNotNull();
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private int count(String sql) throws SQLException {
        try (Connection connection = connection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private String string(String sql) throws SQLException {
        try (Connection connection = connection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getString(1);
        }
    }
}
```

Import `java.sql.Connection`, `java.sql.DriverManager`, `java.sql.ResultSet`, `java.sql.SQLException`, and `java.sql.Statement`.

- [ ] **Step 2: Run the tests**

Run: `.\mvnw.cmd -Dit.test=FlywayMigrationIT verify`

Expected: PASS because Task 1 already added `V1`.
If a test fails, fix the baseline or the assertion before continuing.

- [ ] **Step 3: Commit**

```bash
git add src/test/java/com/aziz0519/aiagent/integration/FlywayMigrationIT.java
git commit -m "test: cover flyway migration and baseline adoption on postgres"
```

---

### Task 3: Cover repository behavior against Postgres

**Files:**
- Create: `src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java`

**Interfaces:**
- Consumes: the `postgres-test` profile, `V1`, and the three Spring Data repositories.
- Produces: no production interfaces.

- [ ] **Step 1: Write the repository tests**

Create `PostgresRepositoryIT` with the container, `@ActiveProfiles("postgres-test")`, and `@Transactional`.
Use this class skeleton:

```java
@Testcontainers
@SpringBootTest
@ActiveProfiles("postgres-test")
@Transactional
class PostgresRepositoryIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired ScrapedPostRepository postRepository;
    @Autowired TrendTopicRepository topicRepository;
    @Autowired TrendAnalysisRepository analysisRepository;
    @Autowired EntityManager entityManager;
}
```

Add these tests.

`duplicateExternalIdOnSamePlatformIsRejected`:

```java
postRepository.saveAndFlush(post("dup", Platform.REDDIT, 1));
assertThatThrownBy(() -> postRepository.saveAndFlush(post("dup", Platform.REDDIT, 2)))
    .isInstanceOf(DataIntegrityViolationException.class);
```

`sameExternalIdOnDifferentPlatformIsAllowed`:

```java
postRepository.saveAndFlush(post("shared", Platform.REDDIT, 1));
postRepository.saveAndFlush(post("shared", Platform.HACKERNEWS, 2));
assertThat(postRepository.count()).isEqualTo(2);
```

`derivedQueriesReturnExpectedRows`:

```java
ScrapedPost a = postRepository.saveAndFlush(post("a", Platform.REDDIT, 5));
ScrapedPost b = postRepository.saveAndFlush(post("b", Platform.REDDIT, 9));
ScrapedPost c = postRepository.saveAndFlush(post("c", Platform.HACKERNEWS, 7));

setScrapedAt(a, LocalDateTime.of(2026, 1, 1, 0, 0));
setScrapedAt(b, LocalDateTime.of(2026, 1, 2, 0, 0));
setScrapedAt(c, LocalDateTime.of(2026, 1, 3, 0, 0));
entityManager.clear();

assertThat(postRepository.findTop200ByOrderByScrapedAtDesc())
    .extracting(ScrapedPost::getExternalId)
    .containsExactly("c", "b", "a");
assertThat(postRepository.findByPlatformOrderByScrapedAtDesc(Platform.REDDIT))
    .extracting(ScrapedPost::getExternalId)
    .containsExactly("b", "a");
assertThat(postRepository.findAllByScrapedAtAfterOrderByScoreDesc(LocalDateTime.of(2026, 1, 1, 12, 0)))
    .extracting(ScrapedPost::getExternalId)
    .containsExactly("b", "c");
assertThat(postRepository.existsByExternalIdAndPlatform("a", Platform.REDDIT)).isTrue();
assertThat(postRepository.existsByExternalIdAndPlatform("a", Platform.HACKERNEWS)).isFalse();
assertThat(((Number) postRepository.countByPlatform(Platform.REDDIT)).longValue()).isEqualTo(2);
```

Add this helper, which uses a bulk update so `@PrePersist` does not overwrite the values:

```java
private void setScrapedAt(ScrapedPost post, LocalDateTime scrapedAt) {
    entityManager.createQuery(
            "update ScrapedPost p set p.scrapedAt = :scrapedAt where p.id = :id")
        .setParameter("scrapedAt", scrapedAt)
        .setParameter("id", post.getId())
        .executeUpdate();
}
```

`prePersistTimestampsAreSet`:

```java
ScrapedPost savedPost = postRepository.saveAndFlush(post("timestamp-post", Platform.REDDIT, 1));
TrendAnalysis savedAnalysis = analysisRepository.saveAndFlush(
    TrendAnalysis.builder().rawAnalysis("raw").platform(Platform.REDDIT).postsAnalysis(1).build());
TrendTopic savedTopic = topicRepository.saveAndFlush(
    TrendTopic.builder().topic("timestamp-topic").primaryPlatform(Platform.REDDIT).build());

assertThat(savedPost.getScrapedAt()).isNotNull();
assertThat(savedAnalysis.getAnalyzedAt()).isNotNull();
assertThat(savedTopic.getDetectedAt()).isNotNull();
```

`longTextAndLazyAnalysisRelationshipRoundTrip`:

- Persist a `TrendAnalysis` with `rawAnalysis` of 1000 characters.
- Persist a `TrendTopic` with 1000-character `summary` and `reasoning`, `Platform.REDDIT`, and the analysis.
- Call `entityManager.clear()` and reload the topic by id.
- Assert the summary still has 1000 characters, the platform is `REDDIT`, and `reloaded.getAnalysis().getRawAnalysis()` still has 1000 characters.
- Assert `reloaded.getAnalysis().getId()` equals the analysis id.

Use a private `post(String externalId, Platform platform, int score)` helper that builds a valid `ScrapedPost` with a non-null title, content, URL, author, and subreddit.

- [ ] **Step 2: Run the tests**

Run: `.\mvnw.cmd -Dit.test=PostgresRepositoryIT verify`

Expected: PASS.

- [ ] **Step 3: Commit**

```bash
git add src/test/java/com/aziz0519/aiagent/integration/PostgresRepositoryIT.java
git commit -m "test: cover repositories against postgres"
```

---

### Task 4: Fix production Reddit property binding and test scheduling

**Files:**
- Modify: `src/main/resources/application.yml`
- Modify: `src/test/resources/application-test.properties`
- Modify: `src/test/resources/application-postgres-test.properties`
- Test: `src/test/java/com/aziz0519/aiagent/integration/PostgresContextIT.java`

**Interfaces:**
- Consumes: `RedditScraper`'s exact `@Value` names, `ResearchScheduler`'s `${scraping.cron}`, and `PostgresContextIT`.
- Produces: production configuration that resolves without test-only placeholder overrides, and test profiles with scheduling disabled.

- [ ] **Step 1: Remove the test-only overrides and prove the production keys fail**

Delete these two lines from `src/test/resources/application-postgres-test.properties`:

```properties
scraping.reddit.subreddits=java,programming,technology
scraping.reddit.postsPerSubreddit=5
```

Run: `.\mvnw.cmd "-Dit.test=PostgresContextIT" verify`

Expected: FAIL with `PlaceholderResolutionException` for `scraping.reddit.subreddits` or `scraping.reddit.postsPerSubreddit`.
This proves `application.yml` does not currently supply keys that `RedditScraper` can resolve.

- [ ] **Step 2: Fix the production keys**

In `src/main/resources/application.yml`, replace the Reddit block with:

```yaml
  reddit:
    subreddits: technology,science,machinelearning
    postsPerSubreddit: 25
```

`@Value` resolves exact property names.
A YAML sequence only creates indexed keys, and `posts-per-subreddit` is kebab case, so neither matches `RedditScraper`.
A comma-separated scalar converts to `List<String>`, and the camel-case key matches exactly.

- [ ] **Step 3: Disable the research cycle in both test profiles and guard it with a test**

Add this line to both `src/test/resources/application-test.properties` and `src/test/resources/application-postgres-test.properties`:

```properties
scraping.cron=-
```

Spring treats `-` as a disabled cron, so `ResearchScheduler` registers no scheduled task.
This prevents a test run from scraping or calling the LLM at a cron boundary.

Add this test to `PostgresContextIT`:

```java
@Autowired
ScheduledTaskHolder scheduledTaskHolder;

@Test
void testProfileDisablesTheScheduler() {
    assertThat(scheduledTaskHolder.getScheduledTasks()).isEmpty();
}
```

Import `org.springframework.scheduling.config.ScheduledTaskHolder`.

- [ ] **Step 4: Run the context test to verify the production keys resolve and scheduling is off**

Run: `.\mvnw.cmd "-Dit.test=PostgresContextIT" verify`

Expected: PASS with two tests.
The Postgres profile inherits the Reddit values from `application.yml`, and the scheduler holds no tasks.

- [ ] **Step 5: Verify the repository suite still passes**

Run: `.\mvnw.cmd "-Dit.test=PostgresRepositoryIT" verify`

Expected: PASS with 5 tests.

- [ ] **Step 6: Verify the H2 suite still passes**

Run: `.\mvnw.cmd test`

Expected: PASS.
The `test` profile still overrides the Reddit values with `java,programming,technology` and `5`.

- [ ] **Step 7: Commit**

```bash
git add src/main/resources/application.yml src/test/resources/application-test.properties src/test/resources/application-postgres-test.properties src/test/java/com/aziz0519/aiagent/integration/PostgresContextIT.java
git commit -m "fix: align reddit properties and disable test scheduling"
```

---

### Task 5: Document the new workflow

**Files:**
- Modify: `AGENTS.md`
- Modify: `docs/superpowers/specs/2026-12-01-phase-2-flyway-postgres-design.md`

**Interfaces:**
- Consumes: the commands and configuration from Tasks 1 to 4.
- Produces: no code interfaces.

- [ ] **Step 1: Update the commands and configuration sections**

In `AGENTS.md`:

- Add `.\mvnw.cmd verify` as the command that runs the Postgres integration tests and requires Docker.
- Keep `.\mvnw.cmd test` documented as the fast H2-only suite.
- Replace the `ddl-auto: update` sentence with: Flyway owns the schema, production uses `ddl-auto: validate`, and the baseline lives at `src/main/resources/db/migration`.
- Note that `application.yml` supplies `postsPerSubreddit` in camel case and `subreddits` as a comma-separated scalar, matching `RedditScraper`'s `@Value` names.
- Add a testing gotcha that Postgres `*IT` classes use Testcontainers 2.0.5 with `postgres:17-alpine` and never need a manually started Postgres server.
- Add a testing gotcha that both test profiles set `scraping.cron=-` so `ResearchScheduler` never fires during a test run.
- Mark Phase 2 as done and leave Phases 3 to 5 unchanged.

- [ ] **Step 2: Reflow multi-sentence lines in the design doc**

In `docs/superpowers/specs/2026-12-01-phase-2-flyway-postgres-design.md`, split each line that holds more than one sentence so every full sentence starts on its own physical line.
The known offenders are line 25 and lines 129 to 131.
Keep the list structure and wording unchanged.

- [ ] **Step 3: Verify both test paths**

Run: `.\mvnw.cmd test`

Expected: PASS without Docker.

Run: `.\mvnw.cmd verify`

Expected: PASS with the Postgres integration tests and Docker running.

- [ ] **Step 4: Commit**

```bash
git add AGENTS.md docs/superpowers/specs/2026-12-01-phase-2-flyway-postgres-design.md
git commit -m "docs: document flyway and postgres integration tests"
```
