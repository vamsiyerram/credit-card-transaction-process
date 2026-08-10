package com.example.ccx.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Optional;
import java.util.UUID;

/**
 * Forwards the merchant identity established by ApiKeyAuthenticationFilter as a
 * trusted internal header, stripping any inbound copy first so a caller can't
 * spoof it. Also stamps a correlation id for end-to-end tracing. Downstream
 * services must only ever trust X-Merchant-Id because it arrives from the
 * gateway on the internal network - never accept it from the public edge.
 */
@Component
public class IdentityForwardingFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String merchantId = (String) exchange.getAttributes().get(ApiKeyAuthenticationFilter.MERCHANT_ID_ATTR);

        String correlationId = Optional.ofNullable(
                        exchange.getRequest().getHeaders().getFirst("X-Correlation-Id"))
                .orElse(UUID.randomUUID().toString());

        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(h -> {
                    h.remove("X-Merchant-Id");
                    h.set("X-Merchant-Id", merchantId);
                    h.set("X-Correlation-Id", correlationId);
                })
                .build();

        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
