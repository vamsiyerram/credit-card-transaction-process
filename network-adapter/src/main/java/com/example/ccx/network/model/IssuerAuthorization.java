package com.example.ccx.network.model;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * In-memory record of an ISO 8583-style authorization this mock issuer produced.
 * A real network adapter would persist this; here it only needs to survive long
 * enough to make retries and reversals idempotent within a running process.
 */
public class IssuerAuthorization {

    private final String stan;
    private final String rrn;
    private final boolean approved;
    private final String authCode;
    private final String declineReason;
    private final AtomicBoolean reversed = new AtomicBoolean(false);

    public IssuerAuthorization(String stan, String rrn, boolean approved, String authCode, String declineReason) {
        this.stan = stan;
        this.rrn = rrn;
        this.approved = approved;
        this.authCode = authCode;
        this.declineReason = declineReason;
    }

    public String stan() {
        return stan;
    }

    public String rrn() {
        return rrn;
    }

    public boolean approved() {
        return approved;
    }

    public String authCode() {
        return authCode;
    }

    public String declineReason() {
        return declineReason;
    }

    /** Returns true if this call performed the reversal, false if it was already reversed. */
    public boolean markReversed() {
        return reversed.compareAndSet(false, true);
    }

    public boolean isReversed() {
        return reversed.get();
    }
}
