package com.example.ccx.reconciliation.consumer;

import com.example.ccx.common.event.Topics;
import com.example.ccx.common.event.TransactionCapturedEvent;
import com.example.ccx.common.event.TransactionSettledEvent;
import com.example.ccx.reconciliation.service.ReconciliationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ReconciliationListener {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationListener.class);

    private final ReconciliationService reconciliationService;
    private final ObjectMapper objectMapper;

    public ReconciliationListener(ReconciliationService reconciliationService, ObjectMapper objectMapper) {
        this.reconciliationService = reconciliationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Topics.TRANSACTION_CAPTURED)
    public void onCaptured(String payload) {
        try {
            reconciliationService.onCaptured(objectMapper.readValue(payload, TransactionCapturedEvent.class));
        } catch (Exception e) {
            log.error("Malformed TransactionCaptured payload: {}", payload, e);
        }
    }

    @KafkaListener(topics = Topics.TRANSACTION_SETTLED)
    public void onSettled(String payload) {
        try {
            reconciliationService.onSettled(objectMapper.readValue(payload, TransactionSettledEvent.class));
        } catch (Exception e) {
            log.error("Malformed TransactionSettled payload: {}", payload, e);
        }
    }
}
