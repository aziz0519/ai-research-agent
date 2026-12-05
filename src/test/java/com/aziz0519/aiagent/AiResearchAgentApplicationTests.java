package com.aziz0519.aiagent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AiResearchAgentApplicationTests {

	@Autowired
	ScheduledTaskHolder scheduledTaskHolder;

	@Autowired
	Environment environment;

	@Test
	void contextLoads() {
	}

	@Test
	void openInViewIsDisabled() {
		assertThat(environment.getProperty("spring.jpa.open-in-view", Boolean.class)).isFalse();
	}

	@Test
	void testProfileDisablesTheScheduler() {
		assertThat(scheduledTaskHolder.getScheduledTasks()).isEmpty();
	}

}
