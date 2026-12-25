package com.anish.insureflow.billing.repository;

import com.anish.insureflow.billing.domain.Invoice;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
}
