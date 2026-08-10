package com.example.ccx.orchestrator.client;

import com.example.ccx.common.dto.FraudDecision;
import com.example.ccx.common.dto.FraudScoreRequest;
import com.example.ccx.common.dto.FraudScoreResponse;
import com.example.ccx.featureflags.api.FeatureFlagService;
import com.example.ccx.orchestrator.config.RestClientFactory;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.function.Supplier;

/**
 * Fraud is sync but must never be allowed to hang or take down authorization
 * when it degrades: a tight read-timeout bounds latency, and a circuit breaker
 * short-circuits further calls once failures cluster. On timeout or an open
 * circuit we apply the fail-open/fail-closed policy - now A/B-tested per
 * merchant via the "fraud-fail-policy" flag instead of a single static value,
 * so this can be toggled per merchant cohort (or globally) without a redeploy.
 */
@Component
public class FraudClient {

    private static final Logger log = LoggerFactory.getLogger(FraudClient.class);
    private static final String FAIL_POLICY_FLAG = "fraud-fail-policy";
    private static final String DEFAULT_FAIL_POLICY = "OPEN";

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;
    private final FeatureFlagService featureFlagService;

    public FraudClient(
            @Value("${services.fraud.base-url}") String baseUrl,
            @Value("${services.fraud.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${services.fraud.read-timeout-ms}") long readTimeoutMs,
            CircuitBreakerRegistry circuitBreakerRegistry,
            FeatureFlagService featureFlagService) {
        this.restClient = RestClientFactory.build(baseUrl, connectTimeoutMs, readTimeoutMs);
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker("fraud");
        this.featureFlagService = featureFlagService;
    }

    public FraudScoreResponse score(FraudScoreRequest request) {
        Supplier<FraudScoreResponse> call = () -> restClient.post()
                .uri("/fraud/score")
                .body(request)
                .retrieve()
                .body(FraudScoreResponse.class);

        try {
            return circuitBreaker.executeSupplier(call);
        } catch (Exception e) {
            String failPolicy = featureFlagService.getVariant(FAIL_POLICY_FLAG, request.merchantId(), DEFAULT_FAIL_POLICY);
            boolean failOpen = "OPEN".equalsIgnoreCase(failPolicy);
            log.warn("Fraud engine unavailable for merchant {} ({}), applying fail-{} policy",
                    request.merchantId(), e.getMessage(), failOpen ? "open" : "closed");
            return failOpen
                    ? new FraudScoreResponse(FraudDecision.REVIEW, -1, "fallback-" + failPolicy)
                    : new FraudScoreResponse(FraudDecision.DECLINE, -1, "fallback-" + failPolicy);
        }
    }
}
