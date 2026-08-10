package com.example.ccx.ledger.repository;

import com.example.ccx.ledger.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Locks the next unpublished batch for this poll cycle. SKIP LOCKED means a
     * second relay instance (if one were ever run for HA) would move on to other
     * rows instead of blocking - not required with a single relay, but it's what
     * makes this pattern safe to scale out later without changing the query.
     */
    @Query(value = "SELECT * FROM outbox_events WHERE published = false " +
            "ORDER BY created_at ASC LIMIT :limit FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<OutboxEvent> lockNextBatch(@Param("limit") int limit);
}
