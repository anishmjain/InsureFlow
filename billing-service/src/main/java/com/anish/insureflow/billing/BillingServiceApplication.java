package com.anish.insureflow.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * billing-service: consumes PolicyIssued, raises invoices and instalments,
 * and owns the dunning state machine.
 *
 * Scheduling is enabled here for the overdue sweep added in Phase 4.
 */
@SpringBootApplication
@EnableScheduling
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }
}
