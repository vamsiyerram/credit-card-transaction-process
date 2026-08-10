package com.example.ccx.gateway.filter;

import com.example.ccx.gateway.config.MerchantRegistry;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Simplified stand-in for mTLS: authenticates the caller from a shared
 * X-Api-Key header and resolves it to a merchant id, stashed as an exchange
 * attribute for downstream filters. The production design (see README) uses
 * mTLS client certs instead - only this filter changes; everything after it
 * (idempotency, identity forwarding, rate limiting) is unaffected because they
 * all just read the "merchantId" exchange attribute this filter sets.
 */
@Component
public class ApiKeyAuthenticationFilter implements GlobalFilter, Ordered {

    public static final String MERCHANT_ID_ATTR = "merchantId";
    private static final String HEADER = "X-Api-Key";

    private final MerchantRegistry merchantRegistry;

    public ApiKeyAuthenticationFilter(MerchantRegistry merchantRegistry) {
        this.merchantRegistry = merchantRegistry;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String apiKey = exchange.getRequest().getHeaders().getFirst(HEADER);
        if (apiKey == null || apiKey.isBlank()) {
            return reject(exchange, "Missing X-Api-Key");
        }

        String merchantId = merchantRegistry.resolve(apiKey);
        if (merchantId == null) {
            return reject(exchange, "Unknown API key");
        }

        exchange.getAttributes().put(MERCHANT_ID_ATTR, merchantId);
        return chain.filter(exchange);
    }

    private Mono<Void> reject(ServerWebExchange exchange, String reason) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("X-Reject-Reason", reason);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -2;
    }
}
