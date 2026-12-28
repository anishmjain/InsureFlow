package com.anish.insureflow.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anish.insureflow.billing.domain.Payment;
import com.anish.insureflow.billing.domain.PaymentFrequency;
import com.anish.insureflow.billing.event.PolicyIssuedEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Every test starts with an unpaid invoice of four instalments, 2500.00 each. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=${BILLING_TEST_DB_URL:jdbc:postgresql://localhost:5432/billing_test}",
        "spring.kafka.listener.auto-startup=false"
})
class PaymentServiceTest {

    private static final BigDecimal FULL_AMOUNT = new BigDecimal("2500.00");

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private OverdueService overdueService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transaction;

    private String policyNumber;

    @BeforeEach
    void raiseAnInvoice() {
        policyNumber = "T-" + UUID.randomUUID().toString().substring(0, 18);
        invoiceService.raiseInvoice(new PolicyIssuedEvent(UUID.randomUUID(), "PolicyIssued", 1, Instant.now(),
                policyNumber, new PolicyIssuedEvent.Payload(policyNumber, "CUS-1", "MOTOR_COMP",
                        LocalDate.of(2027, 1, 1), new BigDecimal("10000.00"), "INR", PaymentFrequency.QUARTERLY)));
    }

    @Test
    void paysOneInstalmentAndTheInvoiceStaysOpen() {
        pay(1, newReference());

        assertThat(statuses()).isEqualTo("OPEN: PAID,DUE,DUE,DUE");
        assertThat(paymentCount()).isEqualTo(1);
    }

    @Test
    void theSameReferenceTwiceReturnsTheFirstPayment() {
        String reference = newReference();

        Payment first = pay(1, reference);
        Payment second = pay(1, reference);

        assertThat(second.getPaymentId()).isEqualTo(first.getPaymentId());
        assertThat(paymentCount()).isEqualTo(1);
    }

    @Test
    void theSameReferenceForAnotherInstalmentIsRefused() {
        String reference = newReference();
        pay(1, reference);

        assertThatThrownBy(() -> pay(2, reference))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("different payment");

        assertThat(statuses()).isEqualTo("OPEN: PAID,DUE,DUE,DUE");
    }

    @Test
    void theSameReferenceWithAnotherAmountIsRefused() {
        String reference = newReference();
        pay(1, reference);

        assertThatThrownBy(() -> paymentService.pay(policyNumber, 1, reference, new BigDecimal("500.00")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("different payment");
    }

    @Test
    void aNewReferenceForAPaidInstalmentIsRefused() {
        pay(1, newReference());

        assertThatThrownBy(() -> pay(1, newReference())).isInstanceOf(IllegalStateException.class);

        assertThat(paymentCount()).isEqualTo(1);
    }

    @Test
    void anythingButTheFullAmountIsRefused() {
        assertThatThrownBy(() -> paymentService.pay(policyNumber, 1, newReference(), new BigDecimal("500.00")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(statuses()).isEqualTo("OPEN: DUE,DUE,DUE,DUE");
        assertThat(paymentCount()).isZero();
    }

    /** 2500 and 2500.00 are the same money, although BigDecimal.equals says they differ. */
    @Test
    void theAmountMayBeWrittenWithoutDecimals() {
        paymentService.pay(policyNumber, 1, newReference(), new BigDecimal("2500"));

        assertThat(statuses()).isEqualTo("OPEN: PAID,DUE,DUE,DUE");
    }

    @Test
    void anOverdueInstalmentCanStillBePaid() {
        overdueService.markOverdue(LocalDate.of(2027, 1, 2));

        pay(1, newReference());

        assertThat(statuses()).isEqualTo("OPEN: PAID,DUE,DUE,DUE");
    }

    @Test
    void theInvoiceClosesWithTheLastPayment() {
        for (int sequenceNo = 1; sequenceNo <= 4; sequenceNo++) {
            pay(sequenceNo, newReference());
        }

        assertThat(statuses()).isEqualTo("CLOSED: PAID,PAID,PAID,PAID");
    }

    @Test
    void theLastTwoPaymentsAtTheSameMomentStillCloseTheInvoice() throws Exception {
        pay(1, newReference());
        pay(2, newReference());

        payAtTheSameMoment(3, newReference(), 4, newReference());

        assertThat(statuses()).isEqualTo("CLOSED: PAID,PAID,PAID,PAID");
    }

    @Test
    void pressingPayTwiceAtTheSameMomentIsOnePayment() throws Exception {
        String reference = newReference();

        payAtTheSameMoment(1, reference, 1, reference);

        assertThat(paymentCount()).isEqualTo(1);
    }

    private Payment pay(int sequenceNo, String reference) {
        return paymentService.pay(policyNumber, sequenceNo, reference, FULL_AMOUNT);
    }

    /** Starts the second payment before the first has committed. */
    private void payAtTheSameMoment(int firstNo, String firstReference, int secondNo, String secondReference)
            throws Exception {
        CompletableFuture<Payment> second = transaction.execute(status -> {
            pay(firstNo, firstReference);
            CompletableFuture<Payment> running = CompletableFuture.supplyAsync(() -> pay(secondNo, secondReference));
            waitUntilBlockedOrDone(running);
            return running;
        });
        second.get(10, TimeUnit.SECONDS);
    }

    private void waitUntilBlockedOrDone(CompletableFuture<Payment> running) {
        for (int i = 0; i < 100 && !running.isDone(); i++) {
            Integer blocked = jdbc.queryForObject(
                    "SELECT count(*) FROM pg_locks WHERE NOT granted AND pg_backend_pid() = ANY(pg_blocking_pids(pid))",
                    Integer.class);
            if (blocked > 0) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static String newReference() {
        return "PAY-" + UUID.randomUUID();
    }

    private Integer paymentCount() {
        return jdbc.queryForObject("""
                SELECT count(*) FROM payment JOIN instalment USING (instalment_id) JOIN invoice USING (invoice_id)
                WHERE policy_number = ?
                """, Integer.class, policyNumber);
    }

    /** For example "OPEN: PAID,DUE,DUE,DUE". */
    private String statuses() {
        return jdbc.queryForObject("""
                SELECT invoice.status || ': ' || string_agg(instalment.status, ',' ORDER BY sequence_no)
                FROM invoice JOIN instalment USING (invoice_id) WHERE policy_number = ? GROUP BY invoice.status
                """, String.class, policyNumber);
    }
}
