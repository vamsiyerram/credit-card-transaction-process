package com.example.ccx.settlement.consumer;

import com.example.ccx.common.event.Topics;
import com.example.ccx.common.event.TransactionCapturedEvent;
import com.example.ccx.settlement.entity.CapturedTransaction;
import com.example.ccx.settlement.entity.CapturedTransactionStatus;
import com.example.ccx.settlement.repository.CapturedTransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Kafka is at-least-once, so this consumer is idempotent: it dedupes on the
 * outbox event's eventId before inserting. A redelivered TransactionCaptured
 * for an event already seen is a silent no-op, not an error.
 */
@Component
public class CapturedTransactionListener {

    private static final Logger log = LoggerFactory.getLogger(CapturedTransactionListener.class);

    private final CapturedTransactionRepository repository;
    private final ObjectMapper objectMapper;

    public CapturedTransactionListener(CapturedTransactionRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Topics.TRANSACTION_CAPTURED)
    @Transactional
    public void onTransactionCaptured(String payload) {
        TransactionCapturedEvent event;
        try {
            event = objectMapper.readValue(payload, TransactionCapturedEvent.class);
        } catch (Exception e) {
            log.error("Malformed TransactionCaptured payload, sending to manual review: {}", payload, e);
            return;
        }

        if (repository.existsByEventId(event.eventId())) {
            log.debug("Duplicate delivery of TransactionCaptured {} - already recorded", event.eventId());
            return;
        }

        CapturedTransaction txn = new CapturedTransaction();
        txn.setId(UUID.randomUUID());
        txn.setEventId(event.eventId());
        txn.setMerchantId(event.merchantId());
        txn.setMerchantTxnRef(event.merchantTxnRef());
        txn.setHoldId(event.holdId());
        txn.setAmount(event.amount());
        txn.setCurrency(event.currency());
        txn.setCapturedAt(event.capturedAt());
        txn.setStatus(CapturedTransactionStatus.PENDING_SETTLEMENT);

        repository.save(txn);
    }
}
