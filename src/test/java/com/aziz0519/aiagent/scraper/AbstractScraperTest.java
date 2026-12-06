package com.aziz0519.aiagent.scraper;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.net.Proxy;

import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.config.ProxyConfig;

import okhttp3.OkHttpClient;

class AbstractScraperTest {

    @Test
    void proxyIsDisabledByDefault() {
        final ProxyConfig proxyConfig = new ProxyConfig();
        final AbstractScraper scraper = new AbstractScraper(proxyConfig);

        final OkHttpClient client = scraper.okHttpClient();

        assertThat(proxyConfig.isEnabled()).isFalse();
        assertThat(client.proxy()).isNull();
    }

    @Test
    void usesConfiguredProxyWhenEnabled() {
        final ProxyConfig proxyConfig = new ProxyConfig();
        proxyConfig.setEnabled(true);
        proxyConfig.setHost("127.0.0.1");
        proxyConfig.setPort(9999);
        final AbstractScraper scraper = new AbstractScraper(proxyConfig);

        final OkHttpClient client = scraper.okHttpClient();

        assertThat(client.proxy())
            .isEqualTo(new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", 9999)));
    }
}
