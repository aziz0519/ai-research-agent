package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.hibernate.SessionFactory;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class FlywayMigrationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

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
        assertApplicationTables("public");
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
        assertAllPlatformsAccepted();
    }

    @Test
    void adoptsExistingSchemaAtBaselineVersion() throws Exception {
        try (Connection connection = connection();
             Statement statement = connection.createStatement()) {
            statement.execute("create schema adoption");
        }

        ScrapedPost existingPost = ScrapedPost.builder()
            .platform(Platform.REDDIT)
            .externalId("legacy-post")
            .title("Post from before Flyway")
            .build();
        try (SessionFactory sessionFactory = new Configuration()
            .addAnnotatedClass(ScrapedPost.class)
            .addAnnotatedClass(TrendTopic.class)
            .addAnnotatedClass(TrendAnalysis.class)
            .setPhysicalNamingStrategy(new PhysicalNamingStrategySnakeCaseImpl())
            .setProperty(AvailableSettings.JAKARTA_JDBC_URL, POSTGRES.getJdbcUrl())
            .setProperty(AvailableSettings.JAKARTA_JDBC_USER, POSTGRES.getUsername())
            .setProperty(AvailableSettings.JAKARTA_JDBC_PASSWORD, POSTGRES.getPassword())
            .setProperty(AvailableSettings.DEFAULT_SCHEMA, "adoption")
            .setProperty(AvailableSettings.HBM2DDL_AUTO, "create-only")
            .setProperty(AvailableSettings.HBM2DDL_HALT_ON_ERROR, "true")
            .buildSessionFactory()) {
            sessionFactory.inTransaction(session -> session.persist(existingPost));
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
        assertApplicationTables("adoption");
        assertThat(count("select count(*) from adoption.scraped_posts "
            + "where id = " + existingPost.getId()
            + " and platform = 'REDDIT' and external_id = 'legacy-post'"
            + " and title = 'Post from before Flyway'")).isEqualTo(1);
    }

    private void assertApplicationTables(String schema) throws SQLException {
        assertThat(count("select count(*) from information_schema.tables "
            + "where table_schema = '" + schema + "' "
            + "and table_name in ('scraped_posts','trend_topics','trend_analysis')")).isEqualTo(3);
    }

    private void assertAllPlatformsAccepted() throws SQLException {
        List<String> inserts = List.of(
            "insert into public.scraped_posts (platform, external_id, title, score, comment_count) "
                + "values (?, 'platform-test', 'Platform test', 0, 0)",
            "insert into public.trend_analysis (platform, raw_analysis, posts_analysis) "
                + "values (?, 'Platform test', 0)",
            "insert into public.trend_topics (primary_platform, topic, mention_count, trend_score) "
                + "values (?, 'Platform test', 0, 0)");
        try (Connection connection = connection()) {
            for (String insert : inserts) {
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    for (Platform platform : Platform.values()) {
                        statement.setString(1, platform.name());
                        assertThat(statement.executeUpdate()).isEqualTo(1);
                    }
                }
            }
        }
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
}
