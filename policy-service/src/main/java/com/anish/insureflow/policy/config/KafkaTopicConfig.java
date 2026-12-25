package com.anish.insureflow.policy.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Creates the topic at startup if it is missing: the broker does not create topics by itself. */
@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic policyEventsTopic(@Value("${insureflow.kafka.policy-events-topic}") String name) {
        // Messages with the same key go to the same partition, so each policy's events stay in order.
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
