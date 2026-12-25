package com.anish.insureflow.policy.service;

import com.anish.insureflow.policy.domain.PaymentFrequency;
import com.anish.insureflow.policy.domain.Policy;
import com.anish.insureflow.policy.exception.PolicyNotFoundException;
import com.anish.insureflow.policy.repository.PolicyRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PolicyService {

    private final PolicyRepository policyRepository;

    public PolicyService(PolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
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
        // Return what save() returns: it is a different object, and the one with timestamps.
        return policyRepository.save(quote);
    }

    @Transactional
    public Policy issue(UUID policyId) {
        // Load first, so an unknown id does not use up a policy number.
        Policy policy = findOrThrow(policyId);
        policy.issue(formatPolicyNumber(policyRepository.nextPolicyNumber()));
        // No save(): the policy is tracked, so the change is written at commit.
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
