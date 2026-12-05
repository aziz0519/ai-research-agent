# Task 8 Report: Disable open-in-view

## What I implemented

Added `open-in-view: false` directly under `spring.jpa` in `src/main/resources/application.yml`, aligned with the existing four-space indentation of that block.
Added an autowired `Environment` field and an `openInViewIsDisabled` test to `AiResearchAgentApplicationTests`, plus the `org.springframework.core.env.Environment` import.
The test asserts `environment.getProperty("spring.jpa.open-in-view", Boolean.class)` is false, exactly as specified in the brief.

## TDD evidence

### RED

Command: `.\mvnw.cmd "-Dtest=AiResearchAgentApplicationTests#openInViewIsDisabled" test`

Result: BUILD FAILURE, `Tests run: 1, Failures: 1, Errors: 0, Skipped: 0`.

Relevant output:

```
[ERROR] com.aziz0519.aiagent.AiResearchAgentApplicationTests.openInViewIsDisabled -- Time elapsed: 0.919 s <<< FAILURE!
java.lang.AssertionError:
Expecting actual not to be null
	at com.aziz0519.aiagent.AiResearchAgentApplicationTests.openInViewIsDisabled(AiResearchAgentApplicationTests.java:28)
```

The failure was expected because `open-in-view` was absent from configuration, so `getProperty(..., Boolean.class)` returned null and AssertJ's `isFalse()` rejected the null actual value.
The same run also logged the matching Spring warning: `spring.jpa.open-in-view is enabled by default. Therefore, database queries may be performed during view rendering.`
That warning disappeared in the GREEN run, which independently confirms the property took effect.

### GREEN

Command: `.\mvnw.cmd "-Dtest=AiResearchAgentApplicationTests#openInViewIsDisabled" test`

Result: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS.

### Full fast suite

Command: `.\mvnw.cmd test`

Result: `Tests run: 61, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS.

No lazy-loading exceptions appeared after disabling open-in-view, so no service or DTO changes were needed.

## Files changed

- `src/main/resources/application.yml`: added `open-in-view: false` under `spring.jpa`.
- `src/test/java/com/aziz0519/aiagent/AiResearchAgentApplicationTests.java`: added the `Environment` import, autowired field, and `openInViewIsDisabled` test.

Commit: `331bf54 chore: disable open-in-view` (2 files changed, 10 insertions).

## Self-review findings

- The test follows the existing field-injection style used by `ScheduledTaskHolder` in the same class.
- The test lives in the default `test` profile context, which inherits `application.yml`, so it verifies the production property value while still running against H2.
- The YAML indentation matches the surrounding block, and the file still parses because the Spring context and the full suite loaded successfully.
- No `open-in-view: true` was added anywhere.
- No unrelated files were staged; the commit contains only the two files required by the brief.
- The assertion is minimal and direct, with no extra configuration checks that the task does not need.

## Concerns

None.
The brief predicted the RED failure as `isFalse()` failing on a `true` default, but the actual failure was `isFalse()` failing on a null value because the property is truly absent until set.
Both describe the same expected RED state and the test is green only after the property is added, so no action is needed.
