package com.example.ccx.orchestrator.client;

import com.example.ccx.common.dto.NetworkAuthorizeRequest;
import com.example.ccx.common.dto.NetworkAuthorizeResponse;
import com.example.ccx.common.dto.NetworkReversalRequest;
import com.example.ccx.common.dto.NetworkReversalResponse;
import com.example.ccx.orchestrator.config.RestClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class NetworkClient {

    private final RestClient restClient;

    public NetworkClient(
            @Value("${services.network.base-url}") String baseUrl,
            @Value("${services.network.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${services.network.read-timeout-ms}") long readTimeoutMs) {
        this.restClient = RestClientFactory.build(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    /**
     * The pivot call. A ResourceAccessException here (read-timeout or connection
     * failure) means we genuinely do not know whether the issuer approved - the
     * caller must treat that case as "compensate defensively", never as "assume
     * declined and do nothing".
     */
    public NetworkAuthorizeResponse authorize(NetworkAuthorizeRequest request) {
        return restClient.post()
                .uri("/network/authorizations")
                .body(request)
                .retrieve()
                .body(NetworkAuthorizeResponse.class);
    }

    /** Compensating action for a timed-out or declined authorization. Idempotent per stan. */
    public NetworkReversalResponse reverse(String stan) {
        return restClient.post()
                .uri("/network/reversals")
                .body(new NetworkReversalRequest(stan))
                .retrieve()
                .body(NetworkReversalResponse.class);
    }
}
