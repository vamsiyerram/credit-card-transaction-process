package com.example.ccx.orchestrator.saga;

import java.util.EnumSet;
import java.util.Set;

public enum SagaStatus {
    NEW,
    TOKENIZED,
    FRAUD_SCORED,
    HOLD_PLACED,
    NETWORK_SUBMITTED,
    APPROVED,
    DECLINED;

    /** Non-terminal statuses are saga-in-flight; the recovery job resumes/compensates these. */
    public static final Set<SagaStatus> NON_TERMINAL =
            EnumSet.of(NEW, TOKENIZED, FRAUD_SCORED, HOLD_PLACED, NETWORK_SUBMITTED);

    public boolean isTerminal() {
        return !NON_TERMINAL.contains(this);
    }
}
