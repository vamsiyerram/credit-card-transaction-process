package com.example.ccx.ledger.repository;

import com.example.ccx.ledger.entity.Hold;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HoldRepository extends JpaRepository<Hold, UUID> {
    Optional<Hold> findByMerchantIdAndMerchantTxnRef(String merchantId, String merchantTxnRef);
}
