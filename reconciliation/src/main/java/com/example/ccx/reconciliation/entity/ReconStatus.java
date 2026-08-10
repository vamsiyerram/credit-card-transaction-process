package com.example.ccx.reconciliation.entity;

public enum ReconStatus {
    AWAITING_SETTLEMENT,
    MATCHED,
    /** A settlement event arrived with no matching capture on record - needs investigation. */
    ANOMALY_SETTLED_WITHOUT_CAPTURE
}
