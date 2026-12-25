package com.anish.insureflow.billing.event;

import com.anish.insureflow.billing.domain.PaymentFrequency;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Billing's own copy of the message from policy-service. The services share the JSON
 * contract (docs/01 - Architecture.md, section 5), not a Java class, so each can be released alone.
 */
public record PolicyIssuedEvent(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String aggregateId,
        Payload payload) {

    public record Payload(
            String policyNumber,
            String customerId,
            String productCode,
            LocalDate inceptionDate,
            BigDecimal premiumAmount,
            String premiumCurrency,
            PaymentFrequency paymentFrequency) {
    }
}
