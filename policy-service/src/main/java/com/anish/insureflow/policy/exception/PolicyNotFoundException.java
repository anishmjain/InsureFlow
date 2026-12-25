package com.anish.insureflow.policy.exception;

import java.util.UUID;

public class PolicyNotFoundException extends RuntimeException {

    public PolicyNotFoundException(UUID policyId) {
        super("No policy found with id " + policyId);
    }
}
