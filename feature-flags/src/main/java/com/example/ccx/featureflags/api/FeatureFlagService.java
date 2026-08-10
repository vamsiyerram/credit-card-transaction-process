package com.example.ccx.featureflags.api;

/**
 * Feature flags + A/B variant selection. Every method takes a defaultValue so
 * a config-service outage degrades to safe, known behavior rather than an
 * exception - a flag provider must never be able to take the host app down.
 */
public interface FeatureFlagService {

    /** Simple on/off check, no bucketing. */
    boolean isEnabled(String flagKey, boolean defaultValue);

    /**
     * Deterministically buckets {@code bucketingKey} (e.g. a merchantId) into
     * one of the flag's weighted variants. The same bucketingKey always maps to
     * the same variant for a given flag+weight distribution - sticky bucketing,
     * which is what makes this usable for A/B testing rather than random noise
     * on every call. Returns {@code defaultVariant} if the flag is disabled,
     * undefined, or has no variants configured.
     */
    String getVariant(String flagKey, String bucketingKey, String defaultVariant);
}
