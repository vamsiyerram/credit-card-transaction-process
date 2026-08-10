package com.example.ccx.reconciliation.service;

import com.example.ccx.common.event.TransactionCapturedEvent;
import com.example.ccx.common.event.TransactionSettledEvent;
import com.example.ccx.reconciliation.entity.ReconRecord;
import com.example.ccx.reconciliation.entity.ReconStatus;
import com.example.ccx.reconciliation.repository.ReconRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Matches capture and settlement events per (merchantId, merchantTxnRef). Both
 * handlers are upserts on that natural key, so redelivery of either event is
 * naturally idempotent - setting the same field to the same value twice is safe,
 * unlike settlement's append-only ledger of captured transactions.
 */
@Service
public class ReconciliationService {

    private final ReconRecordRepository repository;

    public ReconciliationService(ReconRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void onCaptured(TransactionCapturedEvent event) {
        ReconRecord record = repository
                .findByMerchantIdAndMerchantTxnRef(event.merchantId(), event.merchantTxnRef())
                .orElseGet(() -> newRecord(event.merchantId(), event.merchantTxnRef()));

        record.setCapturedAt(event.capturedAt());
        record.setStatus(record.getSettledAt() != null ? ReconStatus.MATCHED : ReconStatus.AWAITING_SETTLEMENT);
        record.setUpdatedAt(Instant.now());
        repository.save(record);
    }

    @Transactional
    public void onSettled(TransactionSettledEvent event) {
        ReconRecord record = repository
                .findByMerchantIdAndMerchantTxnRef(event.merchantId(), event.merchantTxnRef())
                .orElseGet(() -> newRecord(event.merchantId(), event.merchantTxnRef()));

        record.setSettledAt(event.settledAt());
        record.setBatchId(event.batchId());
        record.setStatus(record.getCapturedAt() != null
                ? ReconStatus.MATCHED
                : ReconStatus.ANOMALY_SETTLED_WITHOUT_CAPTURE);
        record.setUpdatedAt(Instant.now());
        repository.save(record);
    }

    private ReconRecord newRecord(String merchantId, String merchantTxnRef) {
        ReconRecord record = new ReconRecord();
        record.setId(UUID.randomUUID());
        record.setMerchantId(merchantId);
        record.setMerchantTxnRef(merchantTxnRef);
        record.setStatus(ReconStatus.AWAITING_SETTLEMENT);
        record.setUpdatedAt(Instant.now());
        return record;
    }
}
