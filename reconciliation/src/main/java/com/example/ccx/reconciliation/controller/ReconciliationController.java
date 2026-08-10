package com.example.ccx.reconciliation.controller;

import com.example.ccx.reconciliation.entity.ReconRecord;
import com.example.ccx.reconciliation.entity.ReconStatus;
import com.example.ccx.reconciliation.repository.ReconRecordRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class ReconciliationController {

    private final ReconRecordRepository repository;

    public ReconciliationController(ReconRecordRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/reconciliation/status")
    public ReconRecord status(@RequestParam String merchantId, @RequestParam String merchantTxnRef) {
        return repository.findByMerchantIdAndMerchantTxnRef(merchantId, merchantTxnRef)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found"));
    }

    @GetMapping("/reconciliation/anomalies")
    public List<ReconRecord> anomalies() {
        return repository.findByStatus(ReconStatus.ANOMALY_SETTLED_WITHOUT_CAPTURE);
    }
}
