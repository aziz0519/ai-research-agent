package com.aziz0519.aiagent.scraper;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.aziz0519.aiagent.config.ProxyConfig;

import lombok.extern.slf4j.Slf4j;
import okhttp3.Credentials;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Fetches and caches an app-only Reddit OAuth token via the client credentials grant.
 * Without a client id/secret, callers fall back to the public JSON endpoints.
 */
@Component
@Slf4j
public class RedditTokenService {

    private static final String DEFAULT_TOKEN_URL = "https://www.reddit.com/api/v1/access_token";
    private static final long REFRESH_MARGIN_SECONDS = 60;

    private final AbstractScraper http;
    private final String clientId;
    private final String clientSecret;
    private final String userAgent;
    private final String tokenUrl;

    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    @Autowired
    public RedditTokenService(@Qualifier("abstractScraper") final AbstractScraper http,
                              final ProxyConfig proxyConfig,
                              @Value("${scraping.reddit.clientId:}") final String clientId,
                              @Value("${scraping.reddit.clientSecret:}") final String clientSecret) {
        this(http, clientId, clientSecret, proxyConfig.getUserAgent(), DEFAULT_TOKEN_URL);
    }

    RedditTokenService(final AbstractScraper http,
                       final String clientId,
                       final String clientSecret,
                       final String userAgent,
                       final String tokenUrl) {
        this.http = http;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.userAgent = userAgent;
        this.tokenUrl = tokenUrl;
    }

    public boolean isConfigured() {
        return this.clientId != null && !this.clientId.isBlank()
                && this.clientSecret != null && !this.clientSecret.isBlank();
    }

    public synchronized String accessToken() throws IOException {
        if (this.accessToken != null && Instant.now().isBefore(this.expiresAt)) {
            return this.accessToken;
        }

        final Request request = new Request.Builder()
                .url(this.tokenUrl)
                .header("Authorization", Credentials.basic(this.clientId, this.clientSecret))
                .header("User-Agent", this.userAgent)
                .post(RequestBody.create(
                        MediaType.get("application/x-www-form-urlencoded"),
                        "grant_type=client_credentials"))
                .build();

        try (Response response = this.http.okHttpClient().newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Reddit token request failed with HTTP code " + response.code());
            }
            assert response.body() != null;
            final JSONObject json = new JSONObject(Objects.requireNonNull(response.body()).string());
            if (json.optString("access_token", "").isBlank()) {
                throw new IOException("Reddit token response did not contain an access_token");
            }
            this.accessToken = json.getString("access_token");
            this.expiresAt = Instant.now()
                    .plusSeconds(json.optLong("expires_in", 3600))
                    .minusSeconds(REFRESH_MARGIN_SECONDS);
            log.debug("Refreshed Reddit OAuth token, expires at {}", this.expiresAt);
            return this.accessToken;
        }
    }
}
