package com.anish.insureflow.billing.domain;

/** How a yearly premium is split. Carrying the count here avoids a switch over the enum. */
public enum PaymentFrequency {
    MONTHLY(12),
    QUARTERLY(4),
    ANNUAL(1);

    private final int instalments;

    PaymentFrequency(int instalments) {
        this.instalments = instalments;
    }

    public int instalments() {
        return instalments;
    }

    public int monthsBetween() {
        return 12 / instalments;
    }
}
