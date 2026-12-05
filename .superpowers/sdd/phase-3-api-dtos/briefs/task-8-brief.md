---

### Task 8: Disable open-in-view

**Files:**
- Modify: `src/main/resources/application.yml`
- Modify: `src/test/java/com/aziz0519/aiagent/AiResearchAgentApplicationTests.java`

**Interfaces:**
- Consumes: none.
- Produces: `spring.jpa.open-in-view: false` in the production configuration.

- [ ] **Step 1: Write the failing assertion**

Add to `AiResearchAgentApplicationTests`:

```java
@Autowired
Environment environment;

@Test
void openInViewIsDisabled() {
    assertThat(environment.getProperty("spring.jpa.open-in-view", Boolean.class)).isFalse();
}
```

Add the `org.springframework.core.env.Environment` import.

- [ ] **Step 2: Run the test to verify it fails**

Run: `.\mvnw.cmd "-Dtest=AiResearchAgentApplicationTests#openInViewIsDisabled" test`

Expected: FAIL because the property is absent and the default is `true`.

- [ ] **Step 3: Disable the property**

Add `open-in-view: false` under `spring.jpa` in `src/main/resources/application.yml`.

- [ ] **Step 4: Run the full fast suite**

Run: `.\mvnw.cmd test`

Expected: `BUILD SUCCESS`.
If a lazy-loading exception appears, move that access into the owning `@Transactional` service method or map the entity to a DTO before returning.
Do not add `open-in-view: true` anywhere.

- [ ] **Step 5: Commit**

```bash
git add src/main/resources/application.yml src/test/java/com/aziz0519/aiagent/AiResearchAgentApplicationTests.java
git commit -m "chore: disable open-in-view"
```

---

