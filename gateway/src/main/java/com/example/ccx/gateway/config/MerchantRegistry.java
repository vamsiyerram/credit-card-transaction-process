package com.example.ccx.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Demo stand-in for mTLS client-cert validation: maps a shared API key to a
 * merchant id. In production this filter is replaced by one that derives the
 * merchant from the validated client certificate principal instead - see
 * ApiKeyAuthenticationFilter for the swap point.
 */
@Component
@ConfigurationProperties(prefix = "gateway")
public class MerchantRegistry {

    private Map<String, String> merchants = Map.of();

    public Map<String, String> getMerchants() {
        return merchants;
    }

    public void setMerchants(Map<String, String> merchants) {
        this.merchants = merchants;
    }

    public String resolve(String apiKey) {
        return merchants.get(apiKey);
    }
}
