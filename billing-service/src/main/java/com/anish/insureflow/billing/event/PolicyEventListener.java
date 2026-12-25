package com.anish.insureflow.billing.event;

import com.anish.insureflow.billing.service.InvoiceService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Receives messages from Kafka and hands them to the service. */
@Component
public class PolicyEventListener {

    private final ObjectMapper objectMapper;
    private final InvoiceService invoiceService;

    public PolicyEventListener(ObjectMapper objectMapper, InvoiceService invoiceService) {
        this.objectMapper = objectMapper;
        this.invoiceService = invoiceService;
    }

    @KafkaListener(topics = "${insureflow.kafka.policy-events-topic}")
    public void onMessage(String message) {
        PolicyIssuedEvent event = objectMapper.readValue(message, PolicyIssuedEvent.class);
        // In another class on purpose: a call within this one would skip @Transactional.
        invoiceService.raiseInvoice(event);
    }
}
