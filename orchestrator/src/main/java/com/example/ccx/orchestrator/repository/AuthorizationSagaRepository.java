package com.example.ccx.orchestrator.repository;

import com.example.ccx.orchestrator.entity.AuthorizationSaga;
import com.example.ccx.orchestrator.saga.SagaStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthorizationSagaRepository extends JpaRepository<AuthorizationSaga, UUID> {

    Optional<AuthorizationSaga> findByMerchantIdAndMerchantTxnRef(String merchantId, String merchantTxnRef);

    List<AuthorizationSaga> findByStatusInAndUpdatedAtBefore(Collection<SagaStatus> statuses, Instant cutoff);
}
