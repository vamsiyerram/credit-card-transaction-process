package com.example.ccx.ledger.service;

import com.example.ccx.common.event.Topics;
import com.example.ccx.ledger.entity.OutboxEvent;
import com.example.ccx.ledger.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Polling-publisher outbox relay: SELECT ... FOR UPDATE SKIP LOCKED, publish,
 * mark sent. Simpler than log-based CDC (Debezium) at the cost of poll latency
 * and needing to manage this locking/ordering ourselves - the right tradeoff
 * for this slice's volume. Swapping to Debezium later means retiring this
 * class; the outbox table and its (aggregate, partition_key) shape don't change.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private static final Map<String, String> EVENT_TYPE_TO_TOPIC = Map.of(
            "TransactionCaptured", Topics.TRANSACTION_CAPTURED
    );

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int batchSize;

    public OutboxRelay(
            OutboxEventRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${outbox.relay.batch-size}") int batchSize) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.fixed-delay-ms}")
    @Transactional
    public void relay() {
        List<OutboxEvent> batch = repository.lockNextBatch(batchSize);
        if (batch.isEmpty()) {
            return;
        }

        for (OutboxEvent event : batch) {
            String topic = EVENT_TYPE_TO_TOPIC.get(event.getEventType());
            if (topic == null) {
                log.error("No topic mapped for outbox event type {} (id={}) - skipping, needs manual intervention",
                        event.getEventType(), event.getId());
                continue;
            }

            // Synchronous send within the DB transaction: if Kafka is down, the
            // whole poll cycle rolls back and the row stays unpublished for the
            // next tick - never marked sent without actually having been sent.
            kafkaTemplate.send(topic, event.getPartitionKey(), event.getPayload()).join();

            event.setPublished(true);
            event.setPublishedAt(Instant.now());
        }

        repository.saveAll(batch);
    }
}
