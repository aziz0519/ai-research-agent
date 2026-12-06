package com.aziz0519.aiagent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import com.aziz0519.aiagent.repository.TrendTopicRepository;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
class LlmAnalysisServiceTest {

    private static final MockWebServer OPEN_AI;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Queue<MockResponse> RESPONSES = new ConcurrentLinkedQueue<>();

    private static final String VALID_TREND_JSON = """
        {"topic":"Agentic RAG","summary":"Teams are wiring retrieval into agents.","reasoning":"Two independent posts mentioned it.","category":"AI/ML","mentionCount":3,"trendScore":0.82,"primaryPlatform":"REDDIT","relatedPostIds":["abc123","def456"]}
        """;

    static {
        OPEN_AI = new MockWebServer();
        try {
            OPEN_AI.start();
        } catch (final IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        OPEN_AI.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(final RecordedRequest request) {
                final MockResponse response = RESPONSES.poll();
                return response == null
                    ? new MockResponse().setResponseCode(503)
                        .setHeader("Content-Type", "application/json")
                        .setBody("{\"error\":{\"message\":\"no queued response\"}}")
                    : response;
            }
        });
    }

    @DynamicPropertySource
    static void openAiProperties(final DynamicPropertyRegistry registry) {
        registry.add("openai.base-url", () -> OPEN_AI.url("/v1/").toString());
        registry.add("openai.api-key", () -> "test-key");
        registry.add("openai.retry-delay-ms", () -> "0");
        registry.add("openai.timeout-seconds", () -> "1");
    }

    @Autowired
    private LlmAnalysisService analysisService;

    @Autowired
    private TrendTopicRepository topicRepository;

    @Autowired
    private TrendAnalysisRepository analysisRepository;

    @AfterAll
    static void stopServer() throws IOException {
        OPEN_AI.shutdown();
    }

    @BeforeEach
    void clearData() throws InterruptedException {
        RESPONSES.clear();
        while (OPEN_AI.takeRequest(0, TimeUnit.MILLISECONDS) != null) {
            // Drain requests left by previous tests.
        }
        this.topicRepository.deleteAll();
        this.analysisRepository.deleteAll();
    }

    @Test
    void sendsChatCompletionsRequestWithBearerAuthAndSystemMessage() throws Exception {
        final String content = "{\"trends\":[" + VALID_TREND_JSON + "]}";
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString(content)));

        this.analysisService.analyze(posts());

        final RecordedRequest request = OPEN_AI.takeRequest();
        assertThat(request.getPath()).isEqualTo("/v1/chat/completions");
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-key");
        assertThat(request.getHeader("x-api-key")).isNull();

        final String body = request.getBody().readUtf8();
        assertThat(body).contains("\"role\":\"system\"");
        assertThat(body).contains("\"role\":\"user\"");
        assertThat(body).doesNotContain("\"system\":");
        assertThat(body).contains(
            "[REDDIT id=abc123] (score: 150, comments: 20) Agentic RAG post",
            "[REDDIT id=def456] (score: 90, comments: 5) Another RAG post",
            "relatedPostIds must only contain ids copied from the id= field of the posts above");
    }

    @Test
    void parsesFencedChatCompletionAndSavesTrendWithCitations() throws Exception {
        final String content = "```json\n{\"trends\":[" + VALID_TREND_JSON + "]}\n```";
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString(content)));

        this.analysisService.analyze(posts());

        final List<TrendTopic> topics = this.topicRepository.findAll();
        assertThat(topics).hasSize(1);
        final TrendTopic topic = topics.get(0);
        assertThat(topic.getTopic()).isEqualTo("Agentic RAG");
        assertThat(topic.getSummary()).isEqualTo("Teams are wiring retrieval into agents.");
        assertThat(topic.getCategory()).isEqualTo("AI/ML");
        assertThat(topic.getMentionCount()).isEqualTo(3);
        assertThat(topic.getTrendScore()).isEqualTo(0.82);
        assertThat(topic.getPrimaryPlatform()).isEqualTo(Platform.REDDIT);
        assertThat(topic.getSamplePostIds()).isEqualTo("abc123,def456");
    }

    @Test
    void doesNotRetryClientErrorsOrPersistAnAnalysis() {
        RESPONSES.add(new MockResponse()
            .setResponseCode(400)
            .setHeader("Content-Type", "application/json")
            .setBody("{\"error\":{\"message\":\"bad request\"}}"));
        final int requestsBefore = OPEN_AI.getRequestCount();

        assertThatThrownBy(() -> this.analysisService.analyze(posts()))
            .isInstanceOf(LlmAnalysisException.class);

        assertThat(this.analysisRepository.count()).isZero();
        assertThat(OPEN_AI.getRequestCount() - requestsBefore).isEqualTo(1);
    }

    @Test
    void retriesTransientRateLimitThenSavesTrends() throws Exception {
        RESPONSES.add(new MockResponse()
            .setResponseCode(429)
            .setHeader("Content-Type", "application/json")
            .setBody("{\"error\":{\"message\":\"rate limited\"}}"));
        final String content = "{\"trends\":[" + VALID_TREND_JSON + "]}";
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString(content)));
        final int requestsBefore = OPEN_AI.getRequestCount();

        this.analysisService.analyze(posts());

        assertThat(OPEN_AI.getRequestCount() - requestsBefore).isEqualTo(2);
        assertThat(this.topicRepository.count()).isEqualTo(1);
    }

    @Test
    void acceptsBareArrayResponse() throws Exception {
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString("[" + VALID_TREND_JSON + "]")));

        this.analysisService.analyze(posts());

        assertThat(this.topicRepository.findAll())
            .extracting(TrendTopic::getTopic)
            .containsExactly("Agentic RAG");
    }

    @Test
    void skipsMalformedEntriesButKeepsValidOnes() throws Exception {
        final String content = "{\"trends\":[{\"topic\":\"\"},"
            + "{\"topic\":\"Bad score\",\"trendScore\":1.5,\"mentionCount\":2},"
            + VALID_TREND_JSON + "]}";
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString(content)));

        this.analysisService.analyze(posts());

        assertThat(this.topicRepository.findAll())
            .extracting(TrendTopic::getTopic)
            .containsExactly("Agentic RAG");
    }

    @Test
    @Timeout(10)
    void timesOutInsteadOfBlockingForeverWhenOpenAiNeverResponds() {
        RESPONSES.add(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));

        final long startedAt = System.nanoTime();

        assertThatThrownBy(() -> this.analysisService.analyze(posts()))
            .isInstanceOf(LlmAnalysisException.class)
            .hasMessage("OpenAI request failed after 3 attempts");

        assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)).isLessThan(10_000);
    }

    @Test
    void leavesNoAnalysisWhenResponseIsNotJson() throws Exception {
        RESPONSES.add(chatCompletion("\"role\": \"assistant\", \"content\": "
            + MAPPER.writeValueAsString("this is not json")));

        assertThatThrownBy(() -> this.analysisService.analyze(posts()))
            .isInstanceOf(LlmAnalysisException.class);

        assertThat(this.analysisRepository.count()).isZero();
    }

    private static MockResponse chatCompletion(final String messageFields) throws JsonProcessingException {
        final String body = """
            {
              "id": "chatcmpl-1",
              "object": "chat.completion",
              "created": 1730000000,
              "model": "gpt-4o-mini",
              "choices": [
                {
                  "index": 0,
                  "message": { %s },
                  "finish_reason": "stop"
                }
              ],
              "usage": {
                "prompt_tokens": 10,
                "completion_tokens": 20,
                "total_tokens": 30
              }
            }
            """.formatted(messageFields);
        return new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody(MAPPER.writeValueAsString(MAPPER.readTree(body)));
    }

    private static List<ScrapedPost> posts() {
        return List.of(
            ScrapedPost.builder()
                .platform(Platform.REDDIT)
                .externalId("abc123")
                .title("Agentic RAG post")
                .score(150)
                .commentCount(20)
                .build(),
            ScrapedPost.builder()
                .platform(Platform.REDDIT)
                .externalId("def456")
                .title("Another RAG post")
                .score(90)
                .commentCount(5)
                .build()
        );
    }
}
