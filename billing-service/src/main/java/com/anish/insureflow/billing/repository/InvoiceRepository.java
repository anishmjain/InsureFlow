package com.anish.insureflow.billing.repository;

import com.anish.insureflow.billing.domain.Invoice;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    /**
     * Reads the invoice and holds it until the transaction ends, so payments on one invoice
     * happen one after another. Otherwise the last two, made together, would each see the
     * other as unpaid, and the invoice would never close.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.policyNumber = :policyNumber")
    Optional<Invoice> findAndLock(String policyNumber);
}
