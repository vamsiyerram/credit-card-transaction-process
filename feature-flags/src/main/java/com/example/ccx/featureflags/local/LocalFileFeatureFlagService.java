package com.example.ccx.featureflags.local;

import com.example.ccx.featureflags.api.FeatureFlagService;
import com.example.ccx.featureflags.bucketing.VariantBucketing;
import com.example.ccx.featureflags.model.FlagSet;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Reads the flag configuration once from a classpath (or file-system) resource.
 * This is both the local-dev/no-AWS-credentials fallback and, wrapped by
 * {@link com.example.ccx.featureflags.appconfig.FallbackFeatureFlagService},
 * the safety net an AppConfig outage falls back to.
 */
public class LocalFileFeatureFlagService implements FeatureFlagService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileFeatureFlagService.class);

    private final FlagSet flagSet;

    public LocalFileFeatureFlagService(Resource resource, ObjectMapper objectMapper) {
        this.flagSet = load(resource, objectMapper);
    }

    private FlagSet load(Resource resource, ObjectMapper objectMapper) {
        try (InputStream in = resource.getInputStream()) {
            FlagSet parsed = objectMapper.readValue(in, FlagSet.class);
            log.info("Loaded {} local feature flag(s) from {}", parsed.flags().size(), resource);
            return parsed;
        } catch (IOException e) {
            log.error("Failed to load local feature-flags resource {} - all flags will use their defaultVariant", resource, e);
            return FlagSet.EMPTY;
        }
    }

    @Override
    public boolean isEnabled(String flagKey, boolean defaultValue) {
        var definition = flagSet.get(flagKey);
        return definition != null ? definition.enabled() : defaultValue;
    }

    @Override
    public String getVariant(String flagKey, String bucketingKey, String defaultVariant) {
        return VariantBucketing.pick(flagKey, flagSet.get(flagKey), bucketingKey, defaultVariant);
    }
}
