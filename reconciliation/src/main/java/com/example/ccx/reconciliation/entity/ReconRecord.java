package com.example.ccx.reconciliation.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recon_records")
@Getter
@Setter
@NoArgsConstructor
public class  ReconRecord {

    @Id
    private UUID id;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(name = "merchant_txn_ref", nullable = false)
    private String merchantTxnRef;

    @Column(name = "captured_at")
    private Instant capturedAt;

    @Column(name = "settled_at")
    private Instant settledAt;

    @Column(name = "batch_id")
    private String batchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReconStatus status;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
