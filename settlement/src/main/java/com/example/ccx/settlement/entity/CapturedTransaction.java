package com.example.ccx.settlement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "captured_transactions")
@Getter
@Setter
@NoArgsConstructor
public class CapturedTransaction {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(name = "merchant_txn_ref", nullable = false)
    private String merchantTxnRef;

    @Column(name = "hold_id", nullable = false)
    private String holdId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private String currency;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CapturedTransactionStatus status;

    @Column(name = "batch_id")
    private UUID batchId;

    @Column(name = "settled_at")
    private Instant settledAt;
}
