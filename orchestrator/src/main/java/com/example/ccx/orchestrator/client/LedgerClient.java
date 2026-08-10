package com.example.ccx.orchestrator.client;

import com.example.ccx.common.dto.HoldRequest;
import com.example.ccx.common.dto.HoldResponse;
import com.example.ccx.orchestrator.config.RestClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class LedgerClient {

    private final RestClient restClient;

    public LedgerClient(
            @Value("${services.ledger.base-url}") String baseUrl,
            @Value("${services.ledger.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${services.ledger.read-timeout-ms}") long readTimeoutMs) {
        this.restClient = RestClientFactory.build(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public HoldResponse placeHold(HoldRequest request) {
        return restClient.post()
                .uri("/ledger/holds")
                .body(request)
                .retrieve()
                .body(HoldResponse.class);
    }

    /** Idempotent: releasing an already-released hold is a no-op on the ledger side. */
    public HoldResponse releaseHold(String holdId) {
        return restClient.post()
                .uri("/ledger/holds/{holdId}/release", holdId)
                .retrieve()
                .body(HoldResponse.class);
    }

    /** Idempotent: capturing an already-captured hold just returns its current state. */
    public HoldResponse capture(String holdId) {
        return restClient.post()
                .uri("/ledger/holds/{holdId}/capture", holdId)
                .retrieve()
                .body(HoldResponse.class);
    }
}
