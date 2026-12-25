package com.anish.insureflow.billing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaErrorConfig {

    /**
     * Retries a failed message every 5 seconds until it works. The default gives up after
     * 10 quick tries and skips it, which here would mean a customer who is never billed.
     */
    @Bean
    CommonErrorHandler retryUntilItWorks() {
        return new DefaultErrorHandler(new FixedBackOff(5000, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
