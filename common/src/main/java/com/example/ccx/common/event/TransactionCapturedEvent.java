package com.example.ccx.common.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published by the ledger's transactional outbox when a hold is captured.
 * Settlement and reconciliation both subscribe to this independently - neither
 * queries the ledger's database directly.
 */
public record TransactionCapturedEvent(
        String eventId,
        String merchantId,
        String merchantTxnRef,
        String holdId,
        BigDecimal amount,
        String currency,
        Instant capturedAt
) {
}
