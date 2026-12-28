package com.anish.insureflow.billing.service;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Every test starts with four instalments, due on the 1st of January, April, July and October 2027. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=${BILLING_TEST_DB_URL:jdbc:postgresql://localhost:5432/billing_test}",
        "spring.kafka.listener.auto-startup=false"
})
class OverdueServiceTest {

    private static final LocalDate FIRST_DUE_DATE = LocalDate.of(2027, 1, 1);

    @Autowired
    private OverdueService overdueService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transaction;

    private String policyNumber;

    @BeforeEach
    void raiseAnInvoice() {
        policyNumber = "T-" + UUID.randomUUID().toString().substring(0, 18);
        invoiceService.raiseInvoice(new PolicyIssuedEvent(UUID.randomUUID(), "PolicyIssued", 1, Instant.now(),
                policyNumber, new PolicyIssuedEvent.Payload(policyNumber, "CUS-1", "MOTOR_COMP", FIRST_DUE_DATE,
                        new BigDecimal("10000.00"), "INR", PaymentFrequency.QUARTERLY)));
    }

    @Test
    void isNotOverdueOnTheDueDateItself() {
        overdueService.markOverdue(FIRST_DUE_DATE);

        assertThat(statuses()).isEqualTo("DUE,DUE,DUE,DUE");
    }

    @Test
    void isOverdueTheDayAfterAndTheOthersAreLeftAlone() {
        overdueService.markOverdue(FIRST_DUE_DATE.plusDays(1));

        assertThat(statuses()).isEqualTo("OVERDUE,DUE,DUE,DUE");
    }

    @Test
    void aMissedNightIsCaughtByTheNextRun() {
        overdueService.markOverdue(FIRST_DUE_DATE.plusDays(2));

        assertThat(statuses()).isEqualTo("OVERDUE,DUE,DUE,DUE");
    }

    @Test
    void runningTwiceMarksNothingTheSecondTime() {
        overdueService.markOverdue(FIRST_DUE_DATE.plusDays(1));

        assertThat(overdueService.markOverdue(FIRST_DUE_DATE.plusDays(1))).isZero();
        assertThat(statuses()).isEqualTo("OVERDUE,DUE,DUE,DUE");
    }

    @Test
    void aPaymentMadeWhileTheSweepRunsIsNotOverwritten() throws Exception {
        CompletableFuture<Integer> sweep = transaction.execute(status -> {
            payFirstInstalment(); // not committed yet, so the sweep has to wait for it
            CompletableFuture<Integer> running = CompletableFuture.supplyAsync(
                    () -> overdueService.markOverdue(FIRST_DUE_DATE.plusDays(1)));
            waitUntilTheSweepIsBlocked();
            return running;
        });
        sweep.get(10, TimeUnit.SECONDS);

        assertThat(statuses()).isEqualTo("PAID,DUE,DUE,DUE");
    }

    private void payFirstInstalment() {
        jdbc.update("""
                UPDATE instalment SET status = 'PAID', paid_at = now()
                WHERE sequence_no = 1 AND invoice_id = (SELECT invoice_id FROM invoice WHERE policy_number = ?)
                """, policyNumber);
    }

    private void waitUntilTheSweepIsBlocked() {
        for (int i = 0; i < 100; i++) {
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
        throw new AssertionError("The sweep never waited for the payment");
    }

    /** For example "OVERDUE,DUE,DUE,DUE". */
    private String statuses() {
        return jdbc.queryForObject("""
                SELECT string_agg(instalment.status, ',' ORDER BY sequence_no)
                FROM instalment JOIN invoice USING (invoice_id) WHERE policy_number = ?
                """, String.class, policyNumber);
    }
}
