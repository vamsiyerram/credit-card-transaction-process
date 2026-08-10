package com.example.ccx.common.dto;

public record FraudScoreResponse(
        FraudDecision decision,
        int riskScore,
        String scoringVariant
) {
}
