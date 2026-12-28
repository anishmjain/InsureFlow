package com.anish.insureflow.billing.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @Column(name = "invoice_id")
    private UUID invoiceId = UUID.randomUUID();

    @Column(name = "policy_number", nullable = false, unique = true, length = 25)
    private String policyNumber;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InvoiceStatus status = InvoiceStatus.OPEN;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt = Instant.now();

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /** Saved together with the invoice. */
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL)
    @OrderBy("sequenceNo")
    private List<Instalment> instalments = new ArrayList<>();

    protected Invoice() {
    }

    /**
     * @param amounts      one per instalment, in order. They must add up to the total exactly.
     * @param firstDueDate when the first is due. The rest follow at the frequency's interval.
     */
    public Invoice(String policyNumber, BigDecimal totalAmount, String currency,
                   PaymentFrequency frequency, LocalDate firstDueDate, List<BigDecimal> amounts) {
        if (amounts.size() != frequency.instalments()) {
            throw new IllegalArgumentException(
                    frequency + " needs " + frequency.instalments() + " instalments, got " + amounts.size());
        }
        BigDecimal sum = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(totalAmount) != 0) {
            throw new IllegalArgumentException("Instalments add up to " + sum + ", not " + totalAmount);
        }
        this.policyNumber = policyNumber;
        this.totalAmount = totalAmount;
        this.currency = currency;
        for (int i = 0; i < amounts.size(); i++) {
            // Counted from the first date each time, so the 31st does not drift to the 28th.
            LocalDate dueDate = firstDueDate.plusMonths((long) i * frequency.monthsBetween());
            instalments.add(new Instalment(this, i + 1, dueDate, amounts.get(i)));
        }
    }

    /** Called after each payment. Stays open while any instalment is unpaid. */
    public void closeIfFullyPaid() {
        int unpaid = instalments.size();
        for (Instalment instalment : instalments) {
            if (instalment.getStatus() == InstalmentStatus.PAID) {
                unpaid--;
            }
        }
        if (unpaid == 0) {
            status = InvoiceStatus.CLOSED;
        }
    }

    public UUID getInvoiceId() {
        return invoiceId;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public List<Instalment> getInstalments() {
        return Collections.unmodifiableList(instalments);
    }
}
