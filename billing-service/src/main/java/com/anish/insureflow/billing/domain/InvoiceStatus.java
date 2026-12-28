package com.anish.insureflow.billing.domain;

public enum InvoiceStatus {
    /** At least one instalment is still unpaid. */
    OPEN,
    /** Every instalment is paid. */
    CLOSED
}
