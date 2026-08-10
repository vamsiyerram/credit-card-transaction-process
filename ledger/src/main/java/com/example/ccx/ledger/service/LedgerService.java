package com.example.ccx.ledger.service;

import com.example.ccx.common.dto.HoldRequest;
import com.example.ccx.common.dto.HoldResponse;
import com.example.ccx.common.dto.HoldStatus;
import com.example.ccx.common.event.TransactionCapturedEvent;
import com.example.ccx.ledger.entity.Hold;
import com.example.ccx.ledger.entity.OutboxEvent;
import com.example.ccx.ledger.repository.HoldRepository;
import com.example.ccx.ledger.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class LedgerService {

    private final HoldRepository repository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public LedgerService(HoldRepository repository, OutboxEventRepository outboxRepository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Idempotent on (merchantId, merchantTxnRef): a retried authorize call for the
     * same transaction returns the existing hold instead of placing a second one.
     */
    @Transactional
    public HoldResponse placeHold(HoldRequest request) {
        Hold existing = repository.findByMerchantIdAndMerchantTxnRef(
                request.merchantId(), request.merchantTxnRef()).orElse(null);
        if (existing != null) {
            return toResponse(existing);
        }

        Hold hold = new Hold();
        hold.setId(UUID.randomUUID());
        hold.setMerchantId(request.merchantId());
        hold.setMerchantTxnRef(request.merchantTxnRef());
        hold.setToken(request.token());
        hold.setAmount(request.amount());
        hold.setCurrency(request.currency());
        hold.setStatus(HoldStatus.ACTIVE);
        hold.setCreatedAt(Instant.now());

        repository.save(hold);
        return toResponse(hold);
    }

    /**
     * Idempotent release: releasing an already-released hold is a no-op, not an
     * error, since this is invoked as a saga compensating action and may be retried.
     */
    @Transactional
    public HoldResponse releaseHold(UUID holdId) {
        Hold hold = repository.findById(holdId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hold not found: " + holdId));

        if (hold.getStatus() == HoldStatus.ACTIVE) {
            hold.setStatus(HoldStatus.RELEASED);
            hold.setReleasedAt(Instant.now());
            repository.save(hold);
        }
        return toResponse(hold);
    }

    /**
     * Captures a hold and, in the same DB transaction, writes the outbox row for
     * TransactionCaptured - the transactional-outbox pattern closing the dual-
     * write problem (ledger write + event publish are never two commits).
     * Idempotent: capturing an already-captured hold just returns its state.
     */
    @Transactional
    public HoldResponse capture(UUID holdId) {
        Hold hold = repository.findById(holdId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hold not found: " + holdId));

        if (hold.getStatus() == HoldStatus.CAPTURED) {
            return toResponse(hold);
        }
        if (hold.getStatus() != HoldStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot capture a hold in status " + hold.getStatus());
        }

        Instant capturedAt = Instant.now();
        hold.setStatus(HoldStatus.CAPTURED);
        hold.setCapturedAt(capturedAt);
        repository.save(hold);

        TransactionCapturedEvent event = new TransactionCapturedEvent(
                UUID.randomUUID().toString(),
                hold.getMerchantId(),
                hold.getMerchantTxnRef(),
                hold.getId().toString(),
                hold.getAmount(),
                hold.getCurrency(),
                capturedAt);

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setId(UUID.randomUUID());
        outboxEvent.setAggregateType("HOLD");
        outboxEvent.setAggregateId(hold.getId().toString());
        outboxEvent.setEventType("TransactionCaptured");
        outboxEvent.setPartitionKey(hold.getMerchantId());
        outboxEvent.setPayload(writeJson(event));
        outboxEvent.setCreatedAt(capturedAt);
        outboxEvent.setPublished(false);
        outboxRepository.save(outboxEvent);

        return toResponse(hold);
    }

    private String writeJson(Object event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox event", e);
        }
    }

    private HoldResponse toResponse(Hold hold) {
        return new HoldResponse(hold.getId().toString(), hold.getStatus());
    }
}
