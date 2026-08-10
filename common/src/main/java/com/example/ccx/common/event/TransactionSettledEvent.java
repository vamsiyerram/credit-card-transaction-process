package com.example.ccx.common.event;

import java.time.Instant;

/** Published by settlement once a captured transaction clears in a batch. */
public record TransactionSettledEvent(
        String eventId,
        String merchantId,
        String merchantTxnRef,
        String batchId,
        Instant settledAt
) {
}
