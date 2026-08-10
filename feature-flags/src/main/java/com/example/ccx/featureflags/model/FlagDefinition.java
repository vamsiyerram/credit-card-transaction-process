package com.example.ccx.featureflags.model;

import java.util.List;

/**
 * One flag's configuration: a kill switch (enabled) plus a weighted variant
 * list for A/B bucketing. When disabled, or when no bucketingKey is supplied,
 * callers get defaultVariant.
 */
public record FlagDefinition(
        boolean enabled,
        List<Variant> variants,
        String defaultVariant
) {
}
