package com.anish.insureflow.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Marks an event as handled. The primary key is what stops a repeat. */
@Entity
@Table(name = "processed_event")
public class ProcessedEvent implements Persistable<UUID> {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "consumed_at", nullable = false)
    private Instant consumedAt;

    protected ProcessedEvent() {
    }

    public ProcessedEvent(UUID eventId, String eventType) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.consumedAt = Instant.now();
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    /**
     * Always an insert. Without this, save() sees an id, finds the existing row and
     * quietly updates it, so a repeated event would not fail.
     */
    @Override
    public boolean isNew() {
        return true;
    }

    public String getEventType() {
        return eventType;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }
}
