package com.example.ccx.orchestrator.saga;

import com.example.ccx.common.dto.*;
import com.example.ccx.orchestrator.client.FraudClient;
import com.example.ccx.orchestrator.client.LedgerClient;
import com.example.ccx.orchestrator.client.NetworkClient;
import com.example.ccx.orchestrator.client.VaultClient;
import com.example.ccx.orchestrator.entity.AuthorizationSaga;
import com.example.ccx.orchestrator.repository.AuthorizationSagaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Orchestration-based saga for card authorization: tokenize -> fraud score ->
 * ledger hold -> network authorize (the pivot). Everything before the pivot is
 * compensatable; the pivot itself gets a reversal-on-timeout compensating
 * action because a lost response there means we genuinely don't know the
 * issuer's outcome. Saga state is persisted after every step so a crash
 * mid-flight can be resumed or compensated by {@link SagaRecoveryService}.
 */
@Service
public class AuthorizationSagaService {

    private static final Logger log = LoggerFactory.getLogger(AuthorizationSagaService.class);

    private final AuthorizationSagaRepository repository;
    private final VaultClient vaultClient;
    private final FraudClient fraudClient;
    private final LedgerClient ledgerClient;
    private final NetworkClient networkClient;
    private final SecureRandom random = new SecureRandom();

    public AuthorizationSagaService(
            AuthorizationSagaRepository repository,
            VaultClient vaultClient,
            FraudClient fraudClient,
            LedgerClient ledgerClient,
            NetworkClient networkClient) {
        this.repository = repository;
        this.vaultClient = vaultClient;
        this.fraudClient = fraudClient;
        this.ledgerClient = ledgerClient;
        this.networkClient = networkClient;
    }

    public AuthorizationResponse authorize(AuthorizationRequest request) {
        AuthorizationSaga existing = repository
                .findByMerchantIdAndMerchantTxnRef(request.merchantId(), request.merchantTxnRef())
                .orElse(null);

        if (existing != null) {
            if (existing.getStatus().isTerminal()) {
                log.info("Idempotent replay for {}/{} -> {}", request.merchantId(), request.merchantTxnRef(), existing.getStatus());
                return toResponse(existing);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Authorization already in progress for this merchant transaction reference");
        }

        AuthorizationSaga saga = new AuthorizationSaga();
        saga.setId(UUID.randomUUID());
        saga.setMerchantId(request.merchantId());
        saga.setMerchantTxnRef(request.merchantTxnRef());
        saga.setAmount(request.amount());
        saga.setCurrency(request.currency());
        saga.setStatus(SagaStatus.NEW);
        saga.setCreatedAt(Instant.now());
        saga.setUpdatedAt(Instant.now());
        repository.save(saga);

        // Step 1: tokenize. Raw PAN lives only on the stack here - it is never
        // persisted in the saga row, matching the vault's PCI-scope isolation.
        TokenizeResponse tokenized = vaultClient.tokenize(request.pan());
        saga.setToken(tokenized.token());
        saga.setStatus(SagaStatus.TOKENIZED);
        saga.touch();
        repository.save(saga);

        // Step 2: fraud score, sync + circuit-breaker-guarded.
        FraudScoreResponse fraud = fraudClient.score(
                new FraudScoreRequest(saga.getToken(), saga.getMerchantId(), saga.getAmount(), saga.getCurrency()));
        saga.setFraudDecision(fraud.decision().name());
        saga.setRiskScore(fraud.riskScore());
        saga.setStatus(SagaStatus.FRAUD_SCORED);
        saga.touch();
        repository.save(saga);

        if (fraud.decision() == FraudDecision.DECLINE) {
            // Easy path: nothing committed downstream yet, no compensation needed.
            return decline(saga, "FRAUD_DECLINE");
        }

        // Step 3: place the ledger hold. Not a payment - just reserves the amount.
        HoldResponse hold = ledgerClient.placeHold(new HoldRequest(
                saga.getMerchantId(), saga.getMerchantTxnRef(), saga.getToken(), saga.getAmount(), saga.getCurrency()));
        saga.setHoldId(hold.holdId());
        saga.setStatus(SagaStatus.HOLD_PLACED);
        saga.touch();
        repository.save(saga);

        // Assign the stan before the pivot call so a lost response still leaves us
        // a key to reverse against - the issuer only ever echoes it back.
        String stan = generateStan();
        saga.setStan(stan);
        saga.setStatus(SagaStatus.NETWORK_SUBMITTED);
        saga.touch();
        repository.save(saga);

        // Step 4: the pivot. Everything before this point is compensatable;
        // after a successful response here, the outcome is committed.
        try {
            NetworkAuthorizeResponse networkResponse = networkClient.authorize(new NetworkAuthorizeRequest(
                    stan, hold.holdId(), saga.getToken(), saga.getMerchantId(), saga.getMerchantTxnRef(),
                    saga.getAmount(), saga.getCurrency()));

            saga.setRrn(networkResponse.rrn());

            if (networkResponse.approved()) {
                saga.setStatus(SagaStatus.APPROVED);
                saga.setAuthCode(networkResponse.authCode());
                saga.touch();
                repository.save(saga);
                return toResponse(saga);
            }

            // Issuer decline: also the easy path - release the hold, return clean decline.
            safeReleaseHold(hold.holdId());
            return decline(saga, networkResponse.declineReason() != null
                    ? networkResponse.declineReason() : "ISSUER_DECLINE");

        } catch (Exception e) {
            // We do not know whether the issuer approved. Compensate defensively:
            // fire the reversal (idempotent per stan) and release the hold.
            log.error("Network authorize timed out/failed for saga {} (stan={}): {}",
                    saga.getId(), stan, e.getMessage());
            safeReverse(stan);
            safeReleaseHold(hold.holdId());
            return decline(saga, "NETWORK_TIMEOUT_COMPENSATED");
        }
    }

    /**
     * Capture is owned by the ledger (it's a ledger/accounting concern, not part
     * of the auth saga), so this is a thin pass-through: look up the saga to
     * translate a public transactionId into the ledger's holdId and confirm the
     * saga actually approved, then hand off. Ledger enforces idempotency itself.
     */
    public HoldResponse capture(UUID transactionId) {
        AuthorizationSaga saga = repository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found: " + transactionId));

        if (saga.getStatus() != SagaStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot capture a transaction in status " + saga.getStatus());
        }

        return ledgerClient.capture(saga.getHoldId());
    }

    private AuthorizationResponse decline(AuthorizationSaga saga, String reason) {
        saga.setStatus(SagaStatus.DECLINED);
        saga.setDeclineReason(reason);
        saga.touch();
        repository.save(saga);
        return toResponse(saga);
    }

    private void safeReleaseHold(String holdId) {
        try {
            ledgerClient.releaseHold(holdId);
        } catch (Exception e) {
            log.error("Failed to release hold {} - needs manual intervention: {}", holdId, e.getMessage());
        }
    }

    private void safeReverse(String stan) {
        try {
            networkClient.reverse(stan);
        } catch (Exception e) {
            log.error("Failed to fire network reversal for stan {} - needs manual intervention: {}", stan, e.getMessage());
        }
    }

    private String generateStan() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    private AuthorizationResponse toResponse(AuthorizationSaga saga) {
        AuthorizationStatus status = switch (saga.getStatus()) {
            case APPROVED -> AuthorizationStatus.APPROVED;
            case DECLINED -> AuthorizationStatus.DECLINED;
            default -> AuthorizationStatus.IN_PROGRESS;
        };
        return new AuthorizationResponse(saga.getId().toString(), status, saga.getAuthCode(), saga.getDeclineReason());
    }
}
