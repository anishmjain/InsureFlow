package com.anish.insureflow.billing.controller;

import com.anish.insureflow.billing.dto.PaymentRequest;
import com.anish.insureflow.billing.dto.PaymentResponse;
import com.anish.insureflow.billing.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** A retry with the same reference gets the same 200 as the first time. */
    @PostMapping("/{policyNumber}/instalments/{sequenceNo}/payments")
    public PaymentResponse pay(@PathVariable String policyNumber,
                               @PathVariable int sequenceNo,
                               @Valid @RequestBody PaymentRequest request) {
        return PaymentResponse.from(
                paymentService.pay(policyNumber, sequenceNo, request.reference(), request.amount()));
    }
}
