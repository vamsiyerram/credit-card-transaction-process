package com.example.ccx.featureflags.model;

/** A named variant with a relative weight used for percentage-based bucketing. */
public record Variant(String name, int weight) {
}
