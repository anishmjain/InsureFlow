package com.anish.insureflow.policy.outbox;

import java.util.concurrent.ExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends stored messages to Kafka. A message can go out twice, if we stop after sending it
 * and before the commit, but it is never lost. Consumers must ignore repeats by eventId.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, String> kafkaTemplate,
                           @Value("${insureflow.kafka.policy-events-topic}") String topic) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /** The delay counts from the end of one run to the start of the next, so runs never overlap. */
    @Scheduled(fixedDelayString = "${insureflow.outbox.poll-delay-ms}")
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : outboxEventRepository.findTop100ByPublishedAtIsNullOrderByCreatedAt()) {
            if (!send(event)) {
                // Stop here, so later messages do not overtake this one. The next run starts with it.
                return;
            }
            event.markPublished();
        }
    }

    private boolean send(OutboxEvent event) {
        try {
            // get() waits for Kafka to confirm. Without it, a failed send would be marked as sent.
            kafkaTemplate.send(topic, event.getAggregateId(), event.getPayload()).get();
            log.info("Sent {} for {}", event.getEventType(), event.getAggregateId());
            return true;
        } catch (ExecutionException | KafkaException ex) {
            log.warn("Could not send event {}, will retry: {}", event.getEventId(), ex.getMessage());
            return false;
        } catch (InterruptedException ex) {
            // The app is shutting down.
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
