package com.example.ccx.settlement.repository;

import com.example.ccx.settlement.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {
    Optional<Receipt> findByMerchantIdAndMerchantTxnRef(String merchantId, String merchantTxnRef);
}
