package com.aziz0519.aiagent.scraper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.config.ProxyConfig;

import okhttp3.Credentials;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

class RedditTokenServiceTest {

    private MockWebServer server;
    private AbstractScraper http;
    private String tokenUrl;

    @BeforeEach
    void setUp() throws IOException {
        this.server = new MockWebServer();
        this.server.start();
        this.http = new AbstractScraper(new ProxyConfig());
        this.tokenUrl = this.server.url("/api/v1/access_token").toString();
    }

    @AfterEach
    void tearDown() throws IOException {
        this.server.shutdown();
    }

    @Test
    void fetchesAndCachesAClientCredentialsToken() throws Exception {
        this.server.enqueue(new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody("{\"access_token\":\"tok\",\"expires_in\":3600}"));

        final RedditTokenService service =
            new RedditTokenService(this.http, "id", "secret", "test-agent", this.tokenUrl);

        assertThat(service.accessToken()).isEqualTo("tok");
        assertThat(service.accessToken()).isEqualTo("tok");
        assertThat(this.server.getRequestCount()).isEqualTo(1);

        final RecordedRequest request = this.server.takeRequest();
        assertThat(request.getPath()).isEqualTo("/api/v1/access_token");
        assertThat(request.getHeader("Authorization")).isEqualTo(Credentials.basic("id", "secret"));
        assertThat(request.getHeader("User-Agent")).isEqualTo("test-agent");
        assertThat(request.getBody().readUtf8()).isEqualTo("grant_type=client_credentials");
    }

    @Test
    void refreshesWhenTheTokenHasExpired() throws Exception {
        this.server.enqueue(new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody("{\"access_token\":\"one\",\"expires_in\":0}"));
        this.server.enqueue(new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody("{\"access_token\":\"two\",\"expires_in\":3600}"));

        final RedditTokenService service =
            new RedditTokenService(this.http, "id", "secret", "test-agent", this.tokenUrl);

        assertThat(service.accessToken()).isEqualTo("one");
        assertThat(service.accessToken()).isEqualTo("two");
        assertThat(this.server.getRequestCount()).isEqualTo(2);
    }

    @Test
    void isNotConfiguredWithoutCredentials() {
        final RedditTokenService service =
            new RedditTokenService(this.http, "", "", "test-agent", this.tokenUrl);

        assertThat(service.isConfigured()).isFalse();
    }

    @Test
    void failsWithTheStatusWhenRedditRejectsTheTokenRequest() {
        this.server.enqueue(new MockResponse()
            .setResponseCode(401)
            .setBody("{\"message\":\"Unauthorized\",\"error\":401}"));

        final RedditTokenService service =
            new RedditTokenService(this.http, "id", "wrong", "test-agent", this.tokenUrl);

        assertThatThrownBy(service::accessToken)
            .isInstanceOf(IOException.class)
            .hasMessageContaining("401");
    }
}
