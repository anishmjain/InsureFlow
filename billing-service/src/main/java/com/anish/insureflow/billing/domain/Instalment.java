package com.anish.insureflow.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "instalment")
public class Instalment {

    @Id
    @Column(name = "instalment_id")
    private UUID instalmentId = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InstalmentStatus status = InstalmentStatus.DUE;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Instalment() {
    }

    /** Only an Invoice creates its instalments. */
    Instalment(Invoice invoice, int sequenceNo, LocalDate dueDate, BigDecimal amount) {
        this.invoice = invoice;
        this.sequenceNo = sequenceNo;
        this.dueDate = dueDate;
        this.amount = amount;
    }

    /** An overdue instalment may still be paid. */
    public void markPaid(Instant when) {
        if (status == InstalmentStatus.PAID) {
            throw new IllegalStateException("Instalment " + sequenceNo + " is already paid");
        }
        status = InstalmentStatus.PAID;
        paidAt = when;
    }

    public UUID getInstalmentId() {
        return instalmentId;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public InstalmentStatus getStatus() {
        return status;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
