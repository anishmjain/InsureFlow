package com.anish.insureflow.billing.service;

import com.anish.insureflow.billing.domain.InstalmentSplitter;
import com.anish.insureflow.billing.domain.Invoice;
import com.anish.insureflow.billing.domain.ProcessedEvent;
import com.anish.insureflow.billing.event.PolicyIssuedEvent;
import com.anish.insureflow.billing.repository.InvoiceRepository;
import com.anish.insureflow.billing.repository.ProcessedEventRepository;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoiceRepository;
    private final ProcessedEventRepository processedEventRepository;

    public InvoiceService(InvoiceRepository invoiceRepository, ProcessedEventRepository processedEventRepository) {
        this.invoiceRepository = invoiceRepository;
        this.processedEventRepository = processedEventRepository;
    }

    /** Safe to call twice with the same event: the second call does nothing. */
    @Transactional
    public void raiseInvoice(PolicyIssuedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Event {} was already handled, skipping", event.eventId());
            return;
        }
        // Saved with the invoice or not at all. If two copies get past the check together,
        // the primary key lets only one of them commit.
        processedEventRepository.save(new ProcessedEvent(event.eventId(), event.eventType()));

        PolicyIssuedEvent.Payload policy = event.payload();
        List<BigDecimal> amounts = InstalmentSplitter.split(
                policy.premiumAmount(), policy.paymentFrequency().instalments());
        invoiceRepository.save(new Invoice(policy.policyNumber(), policy.premiumAmount(), policy.premiumCurrency(),
                policy.paymentFrequency(), policy.inceptionDate(), amounts));
        log.info("Raised invoice for {}: {} instalments", policy.policyNumber(), amounts.size());
    }
}
