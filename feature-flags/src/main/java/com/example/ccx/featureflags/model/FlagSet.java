package com.example.ccx.featureflags.model;

import java.util.Map;

/** The full configuration document, as delivered by AWS AppConfig or the local fallback file. */
public record FlagSet(Map<String, FlagDefinition> flags) {

    public static final FlagSet EMPTY = new FlagSet(Map.of());

    public FlagDefinition get(String flagKey) {
        return flags.get(flagKey);
    }
}
