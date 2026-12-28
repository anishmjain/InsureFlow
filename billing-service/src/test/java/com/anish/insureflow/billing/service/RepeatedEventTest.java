package com.anish.insureflow.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anish.insureflow.billing.domain.PaymentFrequency;
import com.anish.insureflow.billing.domain.ProcessedEvent;
import com.anish.insureflow.billing.event.PolicyIssuedEvent;
import com.anish.insureflow.billing.repository.ProcessedEventRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Kafka can deliver a message more than once. The customer must still be billed once.
 *
 * Runs on real Postgres, because two of the three guards are database constraints.
 * It has its own database, billing_test, and does not listen to Kafka: otherwise it
 * would read real messages as billing-service.
 *
 * Not @Transactional: raiseInvoice must commit or roll back by itself, as it does in production.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=${BILLING_TEST_DB_URL:jdbc:postgresql://localhost:5432/billing_test}",
        "spring.kafka.listener.auto-startup=false"
})
class RepeatedEventTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private ProcessedEventRepository processedEvents;

    @Autowired
    private JdbcTemplate jdbc;

    /** New for every test, so rows left by earlier runs do not matter. */
    private String policyNumber;

    @BeforeEach
    void newPolicyNumber() {
        policyNumber = "T-" + UUID.randomUUID().toString().substring(0, 18);
    }

    @Test
    void theSameEventTwiceRaisesOneInvoice() {
        PolicyIssuedEvent event = policyIssued(UUID.randomUUID());

        invoiceService.raiseInvoice(event);
        invoiceService.raiseInvoice(event);

        assertThat(invoiceCount()).isEqualTo(1);
        assertThat(instalmentCount()).isEqualTo(12);
        assertThat(amountOwed()).isEqualByComparingTo("10000.00");
    }

    @Test
    void aSecondEventForTheSamePolicyIsRefusedAndLeavesNothingBehind() {
        PolicyIssuedEvent first = policyIssued(UUID.randomUUID());
        PolicyIssuedEvent second = policyIssued(UUID.randomUUID());
        invoiceService.raiseInvoice(first);

        assertThatThrownBy(() -> invoiceService.raiseInvoice(second))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("invoice_one_per_policy");

        assertThat(invoiceCount()).isEqualTo(1);
        // Rolled back with the invoice. If it had stayed, the event would look handled when it was not.
        assertThat(processedEvents.existsById(second.eventId())).isFalse();
    }

    /** Protects ProcessedEvent.isNew(): without it, the second save is a quiet update. */
    @Test
    void theSameEventIdCannotBeRecordedTwice() {
        UUID eventId = UUID.randomUUID();
        processedEvents.save(new ProcessedEvent(eventId, "PolicyIssued"));

        assertThatThrownBy(() -> processedEvents.save(new ProcessedEvent(eventId, "PolicyIssued")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("processed_event_pkey");
    }

    private PolicyIssuedEvent policyIssued(UUID eventId) {
        return new PolicyIssuedEvent(eventId, "PolicyIssued", 1, Instant.now(), policyNumber,
                new PolicyIssuedEvent.Payload(policyNumber, "CUS-1", "MOTOR_COMP", LocalDate.of(2027, 1, 1),
                        new BigDecimal("10000.00"), "INR", PaymentFrequency.MONTHLY));
    }

    private Integer invoiceCount() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM invoice WHERE policy_number = ?", Integer.class, policyNumber);
    }

    private Integer instalmentCount() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM instalment JOIN invoice USING (invoice_id) WHERE policy_number = ?",
                Integer.class, policyNumber);
    }

    private BigDecimal amountOwed() {
        return jdbc.queryForObject(
                "SELECT sum(amount) FROM instalment JOIN invoice USING (invoice_id) WHERE policy_number = ?",
                BigDecimal.class, policyNumber);
    }
}
