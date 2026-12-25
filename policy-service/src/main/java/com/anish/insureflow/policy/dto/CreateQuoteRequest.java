package com.anish.insureflow.policy.dto;

import com.anish.insureflow.policy.domain.PaymentFrequency;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** What a client sends to create a quote. It has no id, status or policy number: those are ours to set. */
public record CreateQuoteRequest(
        @NotBlank @Size(max = 64) String customerId,
        @NotBlank @Size(max = 25) String productCode,
        @NotNull @PositiveOrZero @Digits(integer = 17, fraction = 2) BigDecimal premiumAmount,
        @NotBlank @Size(min = 3, max = 3) String premiumCurrency,
        @NotNull PaymentFrequency paymentFrequency,
        LocalDate inceptionDate,
        LocalDate expiryDate) {
}
