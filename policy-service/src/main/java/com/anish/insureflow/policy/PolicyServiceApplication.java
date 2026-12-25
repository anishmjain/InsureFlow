package com.anish.insureflow.policy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * policy-service: owns the policy aggregate and publishes PolicyIssued.
 *
 * Scheduling is enabled here because the transactional outbox poller added in
 * Phase 2 runs on a fixed delay. It costs nothing until a @Scheduled bean exists.
 */
@SpringBootApplication
@EnableScheduling
public class PolicyServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PolicyServiceApplication.class, args);
    }
}
