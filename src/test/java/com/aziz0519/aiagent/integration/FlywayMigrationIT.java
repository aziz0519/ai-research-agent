package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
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
