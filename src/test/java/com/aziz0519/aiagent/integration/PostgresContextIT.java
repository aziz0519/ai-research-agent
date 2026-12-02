package com.aziz0519.aiagent.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.config.ScheduledTaskHolder;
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
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ScheduledTaskHolder scheduledTaskHolder;

    @Test
    void testProfileDisablesTheScheduler() {
        assertThat(scheduledTaskHolder.getScheduledTasks()).isEmpty();
    }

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
