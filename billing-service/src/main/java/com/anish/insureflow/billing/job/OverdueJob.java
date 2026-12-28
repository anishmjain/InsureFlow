package com.anish.insureflow.billing.job;

import com.anish.insureflow.billing.service.OverdueService;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OverdueJob {

    private final OverdueService overdueService;

    public OverdueJob(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "Asia/Kolkata")
    public void run() {
        // Only this class asks the clock, so a test can give the service any date.
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        overdueService.markOverdue(today);
    }
}
