package com.anish.insureflow.billing.repository;

import com.anish.insureflow.billing.domain.Instalment;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface InstalmentRepository extends JpaRepository<Instalment, UUID> {

    /**
     * Checks the status and changes it in one step, so an instalment paid at the same
     * moment is skipped, not overwritten.
     *
     * @return how many instalments were marked
     */
    @Modifying
    @Query("update Instalment i set i.status = 'OVERDUE' where i.status = 'DUE' and i.dueDate < :today")
    int markOverdue(LocalDate today);
}
