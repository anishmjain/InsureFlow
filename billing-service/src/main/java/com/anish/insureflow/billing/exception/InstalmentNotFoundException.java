package com.anish.insureflow.billing.exception;

public class InstalmentNotFoundException extends RuntimeException {

    public InstalmentNotFoundException(String policyNumber, int sequenceNo) {
        super("No instalment " + sequenceNo + " found for policy " + policyNumber);
    }
}
