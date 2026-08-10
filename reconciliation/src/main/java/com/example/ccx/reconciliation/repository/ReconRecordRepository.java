package com.example.ccx.reconciliation.repository;

import com.example.ccx.reconciliation.entity.ReconRecord;
import com.example.ccx.reconciliation.entity.ReconStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReconRecordRepository extends JpaRepository<ReconRecord, UUID> {
    Optional<ReconRecord> findByMerchantIdAndMerchantTxnRef(String merchantId, String merchantTxnRef);

    List<ReconRecord> findByStatus(ReconStatus status);
}
