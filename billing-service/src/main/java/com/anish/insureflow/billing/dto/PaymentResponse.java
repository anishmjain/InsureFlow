package com.anish.insureflow.billing.dto;

import com.anish.insureflow.billing.domain.Payment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID paymentId, String reference, BigDecimal amount, Instant paidAt) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getPaymentId(), payment.getReference(), payment.getAmount(), payment.getPaidAt());
    }
}
