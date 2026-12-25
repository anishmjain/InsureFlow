package com.anish.insureflow.policy.outbox;

import com.anish.insureflow.policy.domain.PaymentFrequency;
import com.anish.insureflow.policy.domain.Policy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** The message billing receives. The contract is in docs/01 - Architecture.md, section 5. */
public record PolicyIssuedEvent(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String aggregateId,
        Payload payload) {

    public static final String TYPE = "PolicyIssued";

    /** Everything billing needs, so it never has to call back. The amount is text: money never travels as a float. */
    public record Payload(
            String policyNumber,
            String customerId,
            String productCode,
            LocalDate inceptionDate,
            String premiumAmount,
            String premiumCurrency,
            PaymentFrequency paymentFrequency) {
    }

    public static PolicyIssuedEvent from(Policy policy) {
        return new PolicyIssuedEvent(
                UUID.randomUUID(),
                TYPE,
                1,
                Instant.now(),
                policy.getPolicyNumber(),
                new Payload(
                        policy.getPolicyNumber(),
                        policy.getCustomerId(),
                        policy.getProductCode(),
                        policy.getInceptionDate(),
                        policy.getPremiumAmount().toPlainString(),
                        policy.getPremiumCurrency(),
                        policy.getPaymentFrequency()));
    }
}
