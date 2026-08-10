package com.example.ccx.orchestrator.config;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Builds a RestClient with an explicit connect/read timeout per downstream call.
 * The read timeout is what actually manifests a slow issuer as a failure the
 * saga can catch and compensate on - there is no separate "timeout" signal from
 * the server side, only a client that gives up waiting.
 */
public final class RestClientFactory {

    private RestClientFactory() {
    }

    public static RestClient build(String baseUrl, long connectTimeoutMs, long readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
