package com.example.ccx.gateway.filter;

import com.example.ccx.featureflags.api.FeatureFlagService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Per-merchant rate limiting, A/B-tested via the "gateway-rate-limit-profile"
 * flag: merchants bucketed into "strict" get a tighter per-second cap than
 * "standard". Replaces a single static RequestRateLimiter config with one that
 * can vary per merchant cohort and be retuned via AppConfig without a redeploy.
 *
 * Simplified fixed-window counter (in-memory, per gateway instance) rather
 * than the Redis-backed token-bucket Lua script RequestRateLimiter used
 * before: implementing two differently-configured RedisRateLimiter instances
 * selected per-request isn't something the filter factory supports out of the
 * box, and reimplementing its Lua script for this demo would be disproportionate
 * to what's being shown - the flag-driven variant selection, not distributed
 * rate-limiting correctness. A fixed window also means a caller can burst up to
 * ~2x the limit right at a window boundary; acceptable here, worth revisiting
 * before this is load-bearing in production.
 */
@Component
public class FlagDrivenRateLimitFilter implements GlobalFilter, Ordered {

    private static final String FLAG_KEY = "gateway-rate-limit-profile";
    private static final String DEFAULT_VARIANT = "standard";

    private final FeatureFlagService featureFlagService;
    private final int standardPerSecond;
    private final int strictPerSecond;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public FlagDrivenRateLimitFilter(
            FeatureFlagService featureFlagService,
            @Value("${gateway.rate-limit.standard-per-second}") int standardPerSecond,
            @Value("${gateway.rate-limit.strict-per-second}") int strictPerSecond) {
        this.featureFlagService = featureFlagService;
        this.standardPerSecond = standardPerSecond;
        this.strictPerSecond = strictPerSecond;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!exchange.getRequest().getURI().getPath().startsWith("/v1/payments")) {
            return chain.filter(exchange);
        }

        String merchantId = (String) exchange.getAttributes().get(ApiKeyAuthenticationFilter.MERCHANT_ID_ATTR);
        if (merchantId == null) {
            return chain.filter(exchange);
        }

        String variant = featureFlagService.getVariant(FLAG_KEY, merchantId, DEFAULT_VARIANT);
        int limit = "strict".equals(variant) ? strictPerSecond : standardPerSecond;

        Window window = windows.computeIfAbsent(merchantId, k -> new Window());
        if (window.tryAcquire(limit)) {
            return chain.filter(exchange);
        }

        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().add("X-RateLimit-Profile", variant);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return 1;
    }

    /** One-second fixed window per merchant. */
    private static final class Window {
        private final AtomicLong windowStartEpochSecond = new AtomicLong(0);
        private final AtomicInteger count = new AtomicInteger(0);

        boolean tryAcquire(int limit) {
            long currentSecond = System.currentTimeMillis() / 1000;
            if (windowStartEpochSecond.getAndUpdate(prev -> prev == currentSecond ? prev : currentSecond) != currentSecond) {
                count.set(0);
            }
            return count.incrementAndGet() <= limit;
        }
    }
}
