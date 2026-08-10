package com.example.ccx.featureflags.appconfig;

import com.example.ccx.featureflags.api.FeatureFlagService;

/**
 * Serves AWS AppConfig once it has fetched successfully at least once; until
 * then (Terraform not applied yet, no AWS credentials, network partition)
 * transparently falls back to the local file provider so the host service
 * still starts up and behaves sensibly.
 */
public class FallbackFeatureFlagService implements FeatureFlagService {

    private final AppConfigFeatureFlagService primary;
    private final FeatureFlagService fallback;

    public FallbackFeatureFlagService(AppConfigFeatureFlagService primary, FeatureFlagService fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public boolean isEnabled(String flagKey, boolean defaultValue) {
        return primary.hasFetchedSuccessfully()
                ? primary.isEnabled(flagKey, defaultValue)
                : fallback.isEnabled(flagKey, defaultValue);
    }

    @Override
    public String getVariant(String flagKey, String bucketingKey, String defaultVariant) {
        return primary.hasFetchedSuccessfully()
                ? primary.getVariant(flagKey, bucketingKey, defaultVariant)
                : fallback.getVariant(flagKey, bucketingKey, defaultVariant);
    }
}
