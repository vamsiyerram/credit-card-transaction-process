package com.example.ccx.fraud.service;

import com.example.ccx.common.dto.FraudDecision;
import com.example.ccx.common.dto.FraudScoreRequest;
import com.example.ccx.common.dto.FraudScoreResponse;
import com.example.ccx.featureflags.api.FeatureFlagService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Two scoring algorithms, A/B-tested via the "fraud-scoring-strategy" flag,
 * bucketed sticky-per-merchant (see VariantBucketing) so a given merchant's
 * traffic always lands on the same variant rather than flip-flopping request
 * to request. Both are deliberately simple rule-based scorers for demo
 * purposes - a real fraud engine would pull velocity checks, device
 * fingerprints and a trained model into this decision.
 */
@Service
public class RiskScoringService {

    private static final String FLAG_KEY = "fraud-scoring-strategy";
    private static final String DEFAULT_VARIANT = "v1-threshold";

    private static final BigDecimal V1_DECLINE_THRESHOLD = new BigDecimal("9000");
    private static final BigDecimal V1_REVIEW_THRESHOLD = new BigDecimal("1000");

    private final FeatureFlagService featureFlagService;

    public RiskScoringService(FeatureFlagService featureFlagService) {
        this.featureFlagService = featureFlagService;
    }

    public FraudScoreResponse score(FraudScoreRequest request) {
        String variant = featureFlagService.getVariant(FLAG_KEY, request.merchantId(), DEFAULT_VARIANT);

        return "v2-weighted".equals(variant)
                ? scoreV2Weighted(request, variant)
                : scoreV1Threshold(request, variant);
    }

    /** Discrete amount-bucket thresholds - the platform's original scorer. */
    private FraudScoreResponse scoreV1Threshold(FraudScoreRequest request, String variant) {
        BigDecimal amount = request.amount();

        if (amount.compareTo(V1_DECLINE_THRESHOLD) >= 0) {
            return new FraudScoreResponse(FraudDecision.DECLINE, 95, variant);
        }
        if (amount.compareTo(V1_REVIEW_THRESHOLD) >= 0) {
            return new FraudScoreResponse(FraudDecision.REVIEW, 60, variant);
        }
        int score = Math.min(35, amount.intValue() / 20);
        return new FraudScoreResponse(FraudDecision.APPROVE, score, variant);
    }

    /**
     * Continuous curve instead of hard buckets: score rises smoothly with
     * amount, so two transactions a few dollars apart don't land in wildly
     * different risk tiers the way v1's cliff edges (999 vs 1000) can.
     */
    private FraudScoreResponse scoreV2Weighted(FraudScoreRequest request, String variant) {
        double amount = request.amount().doubleValue();
        int score = (int) Math.min(99, Math.round(Math.log10(amount + 1) * 22));

        FraudDecision decision;
        if (score >= 90) {
            decision = FraudDecision.DECLINE;
        } else if (score >= 45) {
            decision = FraudDecision.REVIEW;
        } else {
            decision = FraudDecision.APPROVE;
        }
        return new FraudScoreResponse(decision, score, variant);
    }
}
