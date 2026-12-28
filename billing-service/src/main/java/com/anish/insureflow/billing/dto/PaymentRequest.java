package com.anish.insureflow.billing.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** @param reference made by the client, once per payment. Send the same one when retrying. */
public record PaymentRequest(
        @NotBlank @Size(max = 64) String reference,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
}
