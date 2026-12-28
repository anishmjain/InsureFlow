package com.anish.insureflow.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Money received for one instalment. Never changed after it is saved. */
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @Column(name = "payment_id")
    private UUID paymentId = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instalment_id", nullable = false, updatable = false)
    private Instalment instalment;

    /** Made by the client, once per payment. A retry carries the same one. */
    @Column(name = "reference", nullable = false, updatable = false, unique = true, length = 64)
    private String reference;

    @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "paid_at", nullable = false, updatable = false)
    private Instant paidAt;

    protected Payment() {
    }

    public Payment(Instalment instalment, String reference, BigDecimal amount, Instant paidAt) {
        this.instalment = instalment;
        this.reference = reference;
        this.amount = amount;
        this.paidAt = paidAt;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public Instalment getInstalment() {
        return instalment;
    }

    public String getReference() {
        return reference;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
