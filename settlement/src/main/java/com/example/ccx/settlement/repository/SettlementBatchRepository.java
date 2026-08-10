package com.example.ccx.settlement.repository;

import com.example.ccx.settlement.entity.SettlementBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SettlementBatchRepository extends JpaRepository<SettlementBatch, UUID> {
}
