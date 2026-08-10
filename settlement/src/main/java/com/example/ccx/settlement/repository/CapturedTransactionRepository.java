package com.example.ccx.settlement.repository;

import com.example.ccx.settlement.entity.CapturedTransaction;
import com.example.ccx.settlement.entity.CapturedTransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CapturedTransactionRepository extends JpaRepository<CapturedTransaction, UUID> {
    boolean existsByEventId(String eventId);

    List<CapturedTransaction> findByStatus(CapturedTransactionStatus status);

    Optional<CapturedTransaction> findByMerchantIdAndMerchantTxnRef(String merchantId, String merchantTxnRef);
}
