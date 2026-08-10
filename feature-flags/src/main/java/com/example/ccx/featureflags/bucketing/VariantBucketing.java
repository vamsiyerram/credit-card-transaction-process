package com.example.ccx.featureflags.bucketing;

import com.example.ccx.featureflags.model.FlagDefinition;
import com.example.ccx.featureflags.model.Variant;

import java.util.List;

/**
 * Deterministic weighted bucketing: hash(flagKey + bucketingKey) mod totalWeight,
 * then walk cumulative variant weights. Same inputs always produce the same
 * variant - that's what makes a merchant's A/B assignment sticky across
 * requests and across app restarts, without needing to persist assignments
 * anywhere. String.hashCode() is deterministic across JVM runs per the JDK spec
 * (unlike Object.hashCode()), which is exactly the property this depends on.
 */
public final class VariantBucketing {

    private VariantBucketing() {
    }

    public static String pick(String flagKey, FlagDefinition definition, String bucketingKey, String defaultVariant) {
        if (definition == null || !definition.enabled()) {
            return defaultVariant;
        }
        List<Variant> variants = definition.variants();
        if (variants == null || variants.isEmpty()) {
            return defaultVariant;
        }

        int totalWeight = variants.stream().mapToInt(Variant::weight).sum();
        if (totalWeight <= 0) {
            return defaultVariant;
        }

        String hashInput = flagKey + "::" + (bucketingKey == null ? "" : bucketingKey);
        int bucket = Math.floorMod(hashInput.hashCode(), totalWeight);

        int cumulative = 0;
        for (Variant variant : variants) {
            cumulative += variant.weight();
            if (bucket < cumulative) {
                return variant.name();
            }
        }
        return defaultVariant;
    }
}
