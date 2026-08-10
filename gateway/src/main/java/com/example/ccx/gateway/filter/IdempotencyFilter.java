package com.example.ccx.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Enforces the Idempotency-Key header on mutating payment calls and collapses
 * rapid concurrent retries with a short-lived Redis lock, so two copies of the
 * same request don't both reach the orchestrator. This is NOT the authoritative
 * idempotency store - that lives in the orchestrator's saga table, keyed on
 * (merchantId, merchantTxnRef), and is what actually replays a cached result.
 * This filter only prevents duplicate concurrent traffic from doubling up.
 */
@Component
public class IdempotencyFilter implements GlobalFilter, Ordered {

    private static final String HEADER = "Idempotency-Key";

    private final ReactiveStringRedisTemplate redis;
    private final long ttlSeconds;

    public IdempotencyFilter(
            ReactiveStringRedisTemplate redis,
            @Value("${gateway.idempotency.ttl-seconds}") long ttlSeconds) {
        this.redis = redis;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        if (request.getMethod() != HttpMethod.POST) {
            return chain.filter(exchange);
        }

        String key = request.getHeaders().getFirst(HEADER);
        if (key == null || key.isBlank()) {
            return reject(exchange, HttpStatus.BAD_REQUEST, "Missing Idempotency-Key");
        }

        String merchantId = (String) exchange.getAttributes().get(ApiKeyAuthenticationFilter.MERCHANT_ID_ATTR);
        String redisKey = "idem:" + merchantId + ":" + key;

        return redis.opsForValue()
                .setIfAbsent(redisKey, "in-flight", Duration.ofSeconds(ttlSeconds))
                .flatMap(acquired -> Boolean.TRUE.equals(acquired)
                        ? chain.filter(exchange)
                        : reject(exchange, HttpStatus.CONFLICT, "Duplicate request in progress"));
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String msg) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().add("X-Reject-Reason", msg);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
