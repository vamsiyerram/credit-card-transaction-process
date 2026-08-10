package com.example.ccx.orchestrator.saga;

import com.example.ccx.orchestrator.client.LedgerClient;
import com.example.ccx.orchestrator.client.NetworkClient;
import com.example.ccx.orchestrator.entity.AuthorizationSaga;
import com.example.ccx.orchestrator.repository.AuthorizationSagaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Crash-recovery backstop. If the orchestrator dies mid-saga, the row on disk
 * is the only record of how far the transaction got. On a normal timeout the
 * request thread itself compensates inline (see AuthorizationSagaService); this
 * job exists for the case where the process never got the chance to. Anything
 * it can't compensate stays non-terminal and logged at ERROR - the manual-
 * intervention backstop, in lieu of a dead-letter queue in this slice.
 */
@Component
public class SagaRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(SagaRecoveryService.class);

    private final AuthorizationSagaRepository repository;
    private final LedgerClient ledgerClient;
    private final NetworkClient networkClient;
    private final long stuckAfterSeconds;

    public SagaRecoveryService(
            AuthorizationSagaRepository repository,
            LedgerClient ledgerClient,
            NetworkClient networkClient,
            @Value("${saga.recovery.stuck-after-seconds}") long stuckAfterSeconds) {
        this.repository = repository;
        this.ledgerClient = ledgerClient;
        this.networkClient = networkClient;
        this.stuckAfterSeconds = stuckAfterSeconds;
    }

    @Scheduled(fixedDelayString = "${saga.recovery.fixed-delay-ms}")
    public void recoverStuckSagas() {
        Instant cutoff = Instant.now().minusSeconds(stuckAfterSeconds);
        List<AuthorizationSaga> stuck = repository.findByStatusInAndUpdatedAtBefore(SagaStatus.NON_TERMINAL, cutoff);

        for (AuthorizationSaga saga : stuck) {
            log.warn("Recovering stuck saga {} last seen in status {} at {}", saga.getId(), saga.getStatus(), saga.getUpdatedAt());
            try {
                compensate(saga);
                saga.setStatus(SagaStatus.DECLINED);
                saga.setDeclineReason("RECOVERY_COMPENSATED");
                saga.touch();
                repository.save(saga);
            } catch (Exception e) {
                log.error("Recovery failed for saga {} - requires manual intervention: {}", saga.getId(), e.getMessage());
            }
        }
    }

    private void compensate(AuthorizationSaga saga) {
        if (saga.getStan() != null) {
            networkClient.reverse(saga.getStan());
        }
        if (saga.getHoldId() != null) {
            ledgerClient.releaseHold(saga.getHoldId());
        }
    }
}
