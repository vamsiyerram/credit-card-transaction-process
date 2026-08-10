package com.example.ccx.settlement.controller;

import com.example.ccx.settlement.entity.CapturedTransaction;
import com.example.ccx.settlement.entity.SettlementBatch;
import com.example.ccx.settlement.receipt.ReceiptNotFoundException;
import com.example.ccx.settlement.receipt.ReceiptService;
import com.example.ccx.settlement.repository.CapturedTransactionRepository;
import com.example.ccx.settlement.repository.SettlementBatchRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class SettlementController {

    private final CapturedTransactionRepository capturedRepository;
    private final SettlementBatchRepository batchRepository;
    private final ReceiptService receiptService;

    public SettlementController(CapturedTransactionRepository capturedRepository, SettlementBatchRepository batchRepository,
                                 ReceiptService receiptService) {
        this.capturedRepository = capturedRepository;
        this.batchRepository = batchRepository;
        this.receiptService = receiptService;
    }

    @GetMapping("/settlement/batches")
    public List<SettlementBatch> batches() {
        return batchRepository.findAll();
    }

    @GetMapping("/settlement/transactions")
    public CapturedTransaction transaction(@RequestParam String merchantId, @RequestParam String merchantTxnRef) {
        return capturedRepository.findByMerchantIdAndMerchantTxnRef(merchantId, merchantTxnRef)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found"));
    }

    /** Streams the settled transaction's receipt PDF straight from S3. 404 until the settlement batch has run. */
    @GetMapping("/settlement/receipts/{merchantId}/{merchantTxnRef}")
    public ResponseEntity<byte[]> receipt(@PathVariable String merchantId, @PathVariable String merchantTxnRef) {
        try {
            ReceiptService.ReceiptDownload download = receiptService.download(merchantId, merchantTxnRef);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.fileName() + "\"")
                    .body(download.bytes());
        } catch (ReceiptNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
    }
}
