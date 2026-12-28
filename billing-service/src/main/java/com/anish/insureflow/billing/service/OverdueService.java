package com.anish.insureflow.billing.service;

import com.anish.insureflow.billing.repository.InstalmentRepository;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OverdueService {

    private static final Logger log = LoggerFactory.getLogger(OverdueService.class);

    private final InstalmentRepository instalmentRepository;

    public OverdueService(InstalmentRepository instalmentRepository) {
        this.instalmentRepository = instalmentRepository;
    }

    /**
     * Marks every unpaid instalment whose due date has passed. On the due date itself it is not late yet.
     * Safe to run twice, and a missed night is caught by the next run.
     */
    @Transactional
    public int markOverdue(LocalDate today) {
        int marked = instalmentRepository.markOverdue(today);
        log.info("Marked {} instalments overdue as of {}", marked, today);
        return marked;
    }
}
