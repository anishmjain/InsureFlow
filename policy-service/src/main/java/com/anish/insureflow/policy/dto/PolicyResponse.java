package com.anish.insureflow.policy.dto;

import com.anish.insureflow.policy.domain.PaymentFrequency;
import com.anish.insureflow.policy.domain.Policy;
import com.anish.insureflow.policy.domain.PolicyStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** What a client gets back. Kept separate from the entity so a table change does not change the API. */
public record PolicyResponse(
        UUID policyId,
        String policyNumber,
        String customerId,
        String productCode,
        PolicyStatus status,
        BigDecimal premiumAmount,
        String premiumCurrency,
        PaymentFrequency paymentFrequency,
        LocalDate inceptionDate,
        LocalDate expiryDate,
        Instant createdAt,
        Instant updatedAt) {

    public static PolicyResponse from(Policy policy) {
        return new PolicyResponse(
                policy.getPolicyId(),
                policy.getPolicyNumber(),
                policy.getCustomerId(),
                policy.getProductCode(),
                policy.getStatus(),
                policy.getPremiumAmount(),
                policy.getPremiumCurrency(),
                policy.getPaymentFrequency(),
                policy.getInceptionDate(),
                policy.getExpiryDate(),
                policy.getCreatedAt(),
                policy.getUpdatedAt());
    }
}
