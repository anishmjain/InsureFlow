package com.anish.insureflow.policy.controller;

import com.anish.insureflow.policy.domain.Policy;
import com.anish.insureflow.policy.dto.CreateQuoteRequest;
import com.anish.insureflow.policy.dto.PolicyResponse;
import com.anish.insureflow.policy.service.PolicyService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @PostMapping
    public ResponseEntity<PolicyResponse> createQuote(@Valid @RequestBody CreateQuoteRequest request) {
        Policy quote = policyService.createQuote(
                request.customerId(),
                request.productCode(),
                request.premiumAmount(),
                request.premiumCurrency(),
                request.paymentFrequency(),
                request.inceptionDate(),
                request.expiryDate());
        return ResponseEntity
                .created(URI.create("/api/policies/" + quote.getPolicyId()))
                .body(PolicyResponse.from(quote));
    }

    @PostMapping("/{policyId}/issue")
    public PolicyResponse issue(@PathVariable UUID policyId) {
        return PolicyResponse.from(policyService.issue(policyId));
    }

    @GetMapping("/{policyId}")
    public PolicyResponse getById(@PathVariable UUID policyId) {
        return PolicyResponse.from(policyService.getById(policyId));
    }
}
