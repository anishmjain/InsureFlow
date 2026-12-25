package com.anish.insureflow.policy.service;

import com.anish.insureflow.policy.domain.PaymentFrequency;
import com.anish.insureflow.policy.domain.Policy;
import com.anish.insureflow.policy.exception.PolicyNotFoundException;
import com.anish.insureflow.policy.outbox.OutboxEvent;
import com.anish.insureflow.policy.outbox.OutboxEventRepository;
import com.anish.insureflow.policy.outbox.PolicyIssuedEvent;
import com.anish.insureflow.policy.repository.PolicyRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class PolicyService {

    private final PolicyRepository policyRepository;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;

    public PolicyService(PolicyRepository policyRepository,
                         ObjectMapper objectMapper,
                         OutboxEventRepository outboxEventRepository) {
        this.policyRepository = policyRepository;
        this.objectMapper = objectMapper;
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public Policy createQuote(String customerId,
                              String productCode,
                              BigDecimal premiumAmount,
                              String premiumCurrency,
                              PaymentFrequency paymentFrequency,
                              LocalDate inceptionDate,
                              LocalDate expiryDate) {
        Policy quote = new Policy(customerId, productCode, premiumAmount, premiumCurrency,
                paymentFrequency, inceptionDate, expiryDate);
        return policyRepository.save(quote);
    }

    @Transactional
    public Policy issue(UUID policyId) {
        // Load first, so an unknown id does not use up a policy number.
        Policy policy = findOrThrow(policyId);
        policy.issue(formatPolicyNumber(policyRepository.nextPolicyNumber()));

        // Built after issue(): the event reports what happened, including the new number.
        PolicyIssuedEvent event = PolicyIssuedEvent.from(policy);
        String message = objectMapper.writeValueAsString(event);

        // The policy is already tracked, so its change is written at commit without save().
        // The outbox row is a new object, so it needs one. Both commit together or not at all.
        outboxEventRepository.save(new OutboxEvent(
                event.eventId(), "Policy", event.aggregateId(), event.eventType(), message));
        return policy;
    }

    @Transactional(readOnly = true)
    public Policy getById(UUID policyId) {
        return findOrThrow(policyId);
    }

    private Policy findOrThrow(UUID policyId) {
        return policyRepository.findById(policyId)
                .orElseThrow(() -> new PolicyNotFoundException(policyId));
    }

    private static String formatPolicyNumber(long sequence) {
        return String.format("POL-%d-%06d", LocalDate.now().getYear(), sequence);
    }
}
