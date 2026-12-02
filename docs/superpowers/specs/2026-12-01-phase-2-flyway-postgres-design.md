# Phase 2: Flyway Baseline and Postgres Integration Tests

**Date:** 2026-12-01
**Status:** Implemented

## Intent

Make Flyway the authority for the Postgres schema and prove that schema against real Postgres.
Before Phase 2, Hibernate ran with `ddl-auto: update`, so production schema changes were implicit and untested.
Phase 2 replaces that with a versioned baseline and a Postgres integration suite.

## Goals

- Add `V1__baseline.sql` that reproduces the schema Hibernate creates today exactly.
- Let an existing Hibernate-created database adopt Flyway without replaying `V1` or losing data.
- Switch production to `ddl-auto: validate` so schema drift fails fast.
- Keep `.\mvnw.cmd test` fast and Docker-free by keeping H2 and `create-drop` in the `test` profile.
- Run Postgres integration tests with `.\mvnw.cmd verify` through Maven Failsafe.
- Cover migration application, Hibernate validation, and repository behavior against real Postgres.

## Non-goals

- No new tables, columns, or indexes beyond what the entities already produce.
- No data migration or cleanup of existing rows.
- No DTOs, pagination, or filtering.
  Those are phase 3.
- No CI pipeline changes beyond documenting the new command.

## Constraints

- Spring Boot 4.0.6 manages Flyway 11.14.1 and Testcontainers 2.0.5.
- The Java target is 17, and the local runtime is Java 21.
- Docker 29.5.2 is available locally, but plain tests must not require it.
- Commands run on Windows through `.\mvnw.cmd`.
- Markdown keeps each full sentence on its own line and avoids em dashes.

## Approaches Considered

### Schema authority

1. **Keep Hibernate `ddl-auto: update`.** Rejected because there is no version history, no reviewable DDL, and no way to reproduce a production schema.
2. **Hand-write `V1__baseline.sql` from the entities.** Rejected because subtle type, identity, and constraint differences would only surface later.
3. **Generate `V1__baseline.sql` from Hibernate's actual Postgres DDL, then lock it with `validate`.** Chosen because the baseline starts compatible with the entities and validation proves it on every build.

### Postgres test runtime

1. **Local Postgres at `localhost:5432`.** Rejected because tests would depend on one machine's state and credentials.
2. **Embedded Postgres that downloads native binaries.** Rejected because Windows binary resolution is fragile and the download is another network dependency.
3. **Testcontainers with a pinned Postgres image.** Chosen because it is hermetic, disposable, and already supported by the Boot BOM.

### Where integration tests run

1. **Surefire during `mvnw test` with `disabledWithoutDocker`.** Rejected because the default test run becomes slower and can silently skip coverage.
2. **Failsafe during `mvnw verify` with `*IT` classes.** Chosen by the user because unit tests stay fast and Docker-free while integration coverage has an explicit command.

## Design

### Dependencies

- Add `org.flywaydb:flyway-core`.
- Add `org.flywaydb:flyway-database-postgresql`.
- Add `org.springframework.boot:spring-boot-testcontainers` with test scope.
- Add `org.testcontainers:testcontainers-postgresql` with test scope.
- Add `org.testcontainers:testcontainers-junit-jupiter` with test scope.
- Add the Maven Failsafe plugin, bound to `integration-test` and `verify`, including `**/*IT.java`.

Versions come from the Spring Boot dependency management.

### Configuration

`application.yml`:

- `spring.jpa.hibernate.ddl-auto: validate`
- `spring.flyway.baseline-on-migrate: true`
- `spring.flyway.baseline-version: 1`
- Default migration location `classpath:db/migration`

`application-test.properties`:

- `spring.flyway.enabled=false`, so the H2 suite keeps using `create-drop` and stays unchanged.

Postgres test profile:

- A dedicated properties file or `@SpringBootTest` properties enable Flyway and `validate`.
- Scheduling is disabled, as in the H2 profile.
- `@ServiceConnection` points the datasource at the Testcontainers Postgres instance.

### Baseline migration

- Start a scratch `postgres:17-alpine` container.
- Let Hibernate create the schema from the entities with `ddl-auto: create`.
- Dump the resulting DDL and commit it as `V1__baseline.sql`.
- The baseline includes the three tables, identity columns, the `(platform, external_id)` unique constraint, the `trend_topics.analysis_id` foreign key, and the column types and lengths Hibernate produced.
- After committing the baseline, run the application context with `validate` against a clean container to prove the migration and the entities agree.

`baseline-on-migrate` at version 1 means a non-empty database without a Flyway history table is marked as already at `V1`.
A clean database runs `V1` normally.
This lets the current Hibernate-managed database adopt Flyway without replaying the baseline.

### Integration tests

All integration tests are named `*IT` and live under `src/test/java`.

1. **Migration test.** On a fresh container, assert that Flyway applies `V1`, that `flyway_schema_history` records version 1, and that the expected tables and unique constraint exist.
2. **Baseline adoption test.** Pre-create the Hibernate schema in a separate schema or database, then run Flyway with `baseline-on-migrate` and assert that it baselines at version 1 without executing `V1` again.
3. **Repository tests.** Against the migrated container, cover:
   - The `(platform, external_id)` uniqueness rule rejects duplicates.
   - `ScrapedPostRepository` derived queries return the expected rows.
   - `@PrePersist` sets `scraped_at`, `detected_at`, and `analyzed_at`.
   - `TrendTopic` and `TrendAnalysis` persist with enum, TEXT, and lazy `@ManyToOne` mapping intact.
4. **Context validation test.** The Spring context starts against the container with `ddl-auto: validate`, proving the baseline matches the entities.

### Documentation

Update `AGENTS.md` and any relevant README section:

- `.\mvnw.cmd test` still runs only the H2 suite.
- `.\mvnw.cmd verify` adds the Postgres integration tests and requires Docker.
- The schema is now Flyway-managed, and `ddl-auto` is `validate`.

## What Is Left to the Builder

- Confirm the exact Testcontainers 2.0.5 package names and `@ServiceConnection` compatibility while implementing.
- Capture the real Hibernate DDL rather than approximating it.
- Decide the precise class split between migration, baseline adoption, and repository tests.
- Keep test execution deterministic and free of network calls other than the container image pull.

## Risks

- Testcontainers 2.0 changed artifact names and packages compared with 1.x.
  Compile errors will reveal any mismatch immediately.
- Hibernate 7 DDL details, such as identity syntax and enum check constraints, may differ from older expectations.
  Generating the baseline from Hibernate itself removes the guesswork.
- Baseline adoption is easy to get subtly wrong.
  The dedicated adoption test is the guard.
