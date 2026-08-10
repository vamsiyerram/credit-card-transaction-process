package com.example.ccx.orchestrator.client;

import com.example.ccx.common.dto.TokenizeRequest;
import com.example.ccx.common.dto.TokenizeResponse;
import com.example.ccx.orchestrator.config.RestClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class VaultClient {

    private final RestClient restClient;

    public VaultClient(
            @Value("${services.vault.base-url}") String baseUrl,
            @Value("${services.vault.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${services.vault.read-timeout-ms}") long readTimeoutMs) {
        this.restClient = RestClientFactory.build(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public TokenizeResponse tokenize(String pan) {
        return restClient.post()
                .uri("/vault/tokens")
                .body(new TokenizeRequest(pan))
                .retrieve()
                .body(TokenizeResponse.class);
    }
}
