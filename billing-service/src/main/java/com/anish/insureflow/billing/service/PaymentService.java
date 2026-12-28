package com.anish.insureflow.billing.service;

import com.anish.insureflow.billing.domain.Instalment;
import com.anish.insureflow.billing.domain.Invoice;
import com.anish.insureflow.billing.domain.Payment;
import com.anish.insureflow.billing.exception.InstalmentNotFoundException;
import com.anish.insureflow.billing.repository.InvoiceRepository;
import com.anish.insureflow.billing.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;

    public PaymentService(InvoiceRepository invoiceRepository, PaymentRepository paymentRepository) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
    }

    /** Safe to call twice with the same reference: the second call returns the first payment. */
    @Transactional
    public Payment pay(String policyNumber, int sequenceNo, String reference, BigDecimal amount) {
        Invoice invoice = invoiceRepository.findAndLock(policyNumber)
                .orElseThrow(() -> new InstalmentNotFoundException(policyNumber, sequenceNo));
        Instalment instalment = findInstalment(invoice, sequenceNo);

        // Checked after the lock, so two copies of one request cannot both get past it.
        Optional<Payment> earlier = paymentRepository.findByReference(reference);
        if (earlier.isPresent()) {
            requireSamePayment(earlier.get(), instalment, amount);
            return earlier.get();
        }
        if (amount.compareTo(instalment.getAmount()) != 0) {
            throw new IllegalArgumentException(
                    "Instalment " + sequenceNo + " is " + instalment.getAmount() + ", not " + amount);
        }

        // The invoice and instalment were loaded in this transaction, so their changes are saved when it ends.
        Instant now = Instant.now();
        instalment.markPaid(now);
        invoice.closeIfFullyPaid();
        return paymentRepository.save(new Payment(instalment, reference, amount, now));
    }

    /** A reused reference must not report success for something that was never paid. */
    private static void requireSamePayment(Payment earlier, Instalment instalment, BigDecimal amount) {
        boolean sameInstalment = earlier.getInstalment().getInstalmentId().equals(instalment.getInstalmentId());
        boolean sameAmount = earlier.getAmount().compareTo(amount) == 0;
        if (!sameInstalment || !sameAmount) {
            throw new IllegalStateException(
                    "Reference " + earlier.getReference() + " was already used for a different payment");
        }
    }

    private static Instalment findInstalment(Invoice invoice, int sequenceNo) {
        return invoice.getInstalments().stream()
                .filter(instalment -> instalment.getSequenceNo() == sequenceNo)
                .findFirst()
                .orElseThrow(() -> new InstalmentNotFoundException(invoice.getPolicyNumber(), sequenceNo));
    }
}
