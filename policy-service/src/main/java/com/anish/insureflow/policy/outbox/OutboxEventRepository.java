package com.anish.insureflow.policy.outbox;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /** Unsent messages, oldest first. Limited so a long backlog is worked through in batches. */
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAt();
}
