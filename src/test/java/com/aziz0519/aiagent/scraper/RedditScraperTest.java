package com.aziz0519.aiagent.scraper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.aziz0519.aiagent.config.ProxyConfig;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;

class RedditScraperTest {

    private final ScrapedPostRepository postRepository = mock(ScrapedPostRepository.class);
    private final RedditTokenService tokenService = mock(RedditTokenService.class);

    @Test
    void usesTheOauthEndpointAndBearerTokenWhenConfigured() throws Exception {
        when(this.tokenService.isConfigured()).thenReturn(true);
        when(this.tokenService.accessToken()).thenReturn("tok");

        final RedditScraper scraper = scraper();
        doReturn(listingJson()).when(scraper).fetch(anyString(), anyMap());
        doReturn("1.2.3.4").when(scraper).detectProxyIp();

        final List<ScrapedPost> posts = scraper.scrape();

        assertThat(posts).hasSize(1);
        assertThat(posts.get(0).getExternalId()).isEqualTo("abc");

        final ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        final ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(scraper).fetch(url.capture(), headers.capture());
        assertThat(url.getValue())
            .isEqualTo("https://oauth.reddit.com/r/technology/hot?limit=5&raw_json=1");
        assertThat(headers.getValue()).containsEntry("Authorization", "bearer tok");
    }

    @Test
    void fallsBackToThePublicJsonEndpointWithoutCredentials() throws Exception {
        when(this.tokenService.isConfigured()).thenReturn(false);

        final RedditScraper scraper = scraper();
        doReturn(listingJson()).when(scraper).fetch(anyString(), anyMap());
        doReturn("1.2.3.4").when(scraper).detectProxyIp();

        scraper.scrape();

        final ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        final ArgumentCaptor<Map<String, String>> headers = ArgumentCaptor.forClass(Map.class);
        verify(scraper).fetch(url.capture(), headers.capture());
        assertThat(url.getValue())
            .isEqualTo("https://reddit.com/r/technology/hot.json?limit=5");
        assertThat(headers.getValue()).isEmpty();
    }

    private RedditScraper scraper() {
        final RedditScraper scraper =
            spy(new RedditScraper(new ProxyConfig(), this.postRepository, this.tokenService));
        scraper.setSubreddits(List.of("technology"));
        scraper.setPostsPerSubreddit(5);
        scraper.setApiBaseUrl("https://oauth.reddit.com");
        return scraper;
    }

    private String listingJson() {
        return """
            {"data":{"children":[{"data":{"id":"abc","title":"Title","selftext":"",
            "created_utc":1730000000,"url":"https://example.com","author":"someone",
            "score":10,"num_comments":2,"subreddit":"technology"}}]}}
            """;
    }
}
