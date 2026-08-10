package com.example.ccx.orchestrator.entity;

import com.example.ccx.orchestrator.saga.SagaStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Persisted state of one authorization saga. A row is written after every step
 * transition so that on a crash mid-flight, the recovery job can tell exactly
 * which downstream calls already committed and which compensations still owe.
 */
@Entity
@Table(name = "authorization_sagas")
@Getter
@Setter
@NoArgsConstructor
public class AuthorizationSaga {

    @Id
    private UUID id;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(name = "merchant_txn_ref", nullable = false)
    private String merchantTxnRef;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SagaStatus status;

    private String token;

    @Column(name = "fraud_decision")
    private String fraudDecision;

    @Column(name = "risk_score")
    private Integer riskScore;

    @Column(name = "hold_id")
    private String holdId;

    private String stan;

    private String rrn;

    @Column(name = "auth_code")
    private String authCode;

    @Column(name = "decline_reason")
    private String declineReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void touch() {
        this.updatedAt = Instant.now();
    }
}
