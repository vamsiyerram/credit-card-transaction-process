package com.example.ccx.settlement.service;

import com.example.ccx.common.event.Topics;
import com.example.ccx.common.event.TransactionSettledEvent;
import com.example.ccx.settlement.entity.CapturedTransaction;
import com.example.ccx.settlement.entity.CapturedTransactionStatus;
import com.example.ccx.settlement.entity.SettlementBatch;
import com.example.ccx.settlement.receipt.ReceiptService;
import com.example.ccx.settlement.repository.CapturedTransactionRepository;
import com.example.ccx.settlement.repository.SettlementBatchRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The windowed aggregator: accumulates captured transactions until the network
 * cutoff, generates the clearing/settlement file (a simplified BASE II-style
 * flat file - real Visa/Mastercard formats are far more field-heavy), and emits
 * TransactionSettled for reconciliation and notifications to pick up.
 */
@Service
public class SettlementBatchService {

    private static final Logger log = LoggerFactory.getLogger(SettlementBatchService.class);

    private final CapturedTransactionRepository capturedRepository;
    private final SettlementBatchRepository batchRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final ReceiptService receiptService;
    private final Path outputDir;

    public SettlementBatchService(
            CapturedTransactionRepository capturedRepository,
            SettlementBatchRepository batchRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            ReceiptService receiptService,
            @Value("${settlement.output-dir}") String outputDir) {
        this.capturedRepository = capturedRepository;
        this.batchRepository = batchRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.receiptService = receiptService;
        this.outputDir = Path.of(outputDir);
    }

    @Scheduled(fixedDelayString = "${settlement.batch.fixed-delay-ms}")
    @Transactional
    public void cutBatch() {
        List<CapturedTransaction> pending = capturedRepository.findByStatus(CapturedTransactionStatus.PENDING_SETTLEMENT);
        if (pending.isEmpty()) {
            return;
        }

        Instant cutoffAt = Instant.now();
        UUID batchId = UUID.randomUUID();
        String filePath = writeSettlementFile(batchId, pending);

        BigDecimal total = pending.stream().map(CapturedTransaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        SettlementBatch batch = new SettlementBatch();
        batch.setId(batchId);
        batch.setCutoffAt(cutoffAt);
        batch.setTransactionCount(pending.size());
        batch.setTotalAmount(total);
        batch.setFilePath(filePath);
        batch.setCreatedAt(cutoffAt);
        batchRepository.save(batch);

        for (CapturedTransaction txn : pending) {
            txn.setStatus(CapturedTransactionStatus.SETTLED);
            txn.setBatchId(batchId);
            txn.setSettledAt(cutoffAt);
        }
        capturedRepository.saveAll(pending);

        for (CapturedTransaction txn : pending) {
            TransactionSettledEvent event = new TransactionSettledEvent(
                    UUID.randomUUID().toString(), txn.getMerchantId(), txn.getMerchantTxnRef(),
                    batchId.toString(), cutoffAt);
            kafkaTemplate.send(Topics.TRANSACTION_SETTLED, txn.getMerchantId(), writeJson(event)).join();

            // Best-effort: a receipt that fails to generate/upload is recorded as
            // FAILED (see ReceiptService) but never fails the settlement batch itself.
            receiptService.generateAndUpload(txn, batchId);
        }

        log.info("Cut settlement batch {} with {} transactions, total {} -> {}", batchId, pending.size(), total, filePath);
    }

    private String writeSettlementFile(UUID batchId, List<CapturedTransaction> transactions) {
        try {
            Files.createDirectories(outputDir);
            Path file = outputDir.resolve("batch-" + batchId + ".csv");
            StringBuilder sb = new StringBuilder("merchant_id,merchant_txn_ref,hold_id,amount,currency,captured_at\n");
            for (CapturedTransaction t : transactions) {
                sb.append(t.getMerchantId()).append(',')
                        .append(t.getMerchantTxnRef()).append(',')
                        .append(t.getHoldId()).append(',')
                        .append(t.getAmount()).append(',')
                        .append(t.getCurrency()).append(',')
                        .append(t.getCapturedAt())
                        .append('\n');
            }
            Files.writeString(file, sb.toString());
            return file.toString();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write settlement file for batch " + batchId, e);
        }
    }

    private String writeJson(Object event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize settlement event", e);
        }
    }
}
