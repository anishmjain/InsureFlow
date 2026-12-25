package com.anish.insureflow.policy.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "policy")
public class Policy {

    @Id
    private UUID policyId = UUID.randomUUID();

    @Column(name = "policy_number", unique = true, length = 25)
    private String policyNumber;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "product_code", nullable = false, length = 25)
    private String productCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PolicyStatus status;

    @Column(name = "inception_date")
    private LocalDate inceptionDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "premium_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal premiumAmount;

    @JdbcTypeCode(SqlTypes.CHAR) // column is char(3); a String maps to varchar by default
    @Column(name = "premium_currency", nullable = false, length = 3)
    private String premiumCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_frequency", nullable = false, length = 20)
    private PaymentFrequency paymentFrequency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic lock: a save fails if someone else changed the row since it was read. Null until first saved. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /**
     * For Hibernate only. Protected so application code cannot build an
     * invalid Policy — use the quote constructor below.
     */
    protected Policy() {
    }

    /** Creates a quote. Dates are optional here: a quote may not have them yet. */
    public Policy(String customerId,
                  String productCode,
                  BigDecimal premiumAmount,
                  String premiumCurrency,
                  PaymentFrequency paymentFrequency,
                  LocalDate inceptionDate,
                  LocalDate expiryDate) {
        requireText(customerId, "customerId");
        requireText(productCode, "productCode");
        requireText(premiumCurrency, "premiumCurrency");
        if (premiumAmount == null) {
            throw new IllegalArgumentException("premiumAmount is required");
        }
        if (premiumAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("premiumAmount must not be negative: " + premiumAmount);
        }
        if (paymentFrequency == null) {
            throw new IllegalArgumentException("paymentFrequency is required");
        }
        if (inceptionDate != null && expiryDate != null && !expiryDate.isAfter(inceptionDate)) {
            throw new IllegalArgumentException(
                    "expiryDate " + expiryDate + " must be after inceptionDate " + inceptionDate);
        }

        this.customerId = customerId;
        this.productCode = productCode;
        this.premiumAmount = premiumAmount.setScale(2, RoundingMode.HALF_UP);
        // Throws IllegalArgumentException if this is not an ISO 4217 code.
        this.premiumCurrency = Currency.getInstance(premiumCurrency).getCurrencyCode();
        this.paymentFrequency = paymentFrequency;
        this.inceptionDate = inceptionDate;
        this.expiryDate = expiryDate;
        this.status = PolicyStatus.QUOTED;
    }

    public void issue(String policyNumber) {
        requireText(policyNumber, "policyNumber");
        if (status != PolicyStatus.QUOTED) {
            throw illegalTransition("issue");
        }
        // Billing counts the due dates from this, so a policy without it could never be billed.
        if (inceptionDate == null) {
            throw new IllegalStateException("Cannot issue policy " + policyId + ": it has no inceptionDate");
        }
        this.policyNumber = policyNumber;
        this.status = PolicyStatus.ISSUED;
    }

    public void lapse() {
        if (status != PolicyStatus.ISSUED) {
            throw illegalTransition("lapse");
        }
        this.status = PolicyStatus.LAPSED;
    }

    public void cancel() {
        if (status != PolicyStatus.QUOTED && status != PolicyStatus.ISSUED) {
            throw illegalTransition("cancel");
        }
        this.status = PolicyStatus.CANCELLED;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }

    private IllegalStateException illegalTransition(String action) {
        return new IllegalStateException("Cannot " + action + " policy " + policyId + ": status is " + status);
    }

    // No setters: state changes only through issue/lapse/cancel.

    public UUID getPolicyId() {
        return policyId;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getProductCode() {
        return productCode;
    }

    public PolicyStatus getStatus() {
        return status;
    }

    public LocalDate getInceptionDate() {
        return inceptionDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public BigDecimal getPremiumAmount() {
        return premiumAmount;
    }

    public String getPremiumCurrency() {
        return premiumCurrency;
    }

    public PaymentFrequency getPaymentFrequency() {
        return paymentFrequency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
