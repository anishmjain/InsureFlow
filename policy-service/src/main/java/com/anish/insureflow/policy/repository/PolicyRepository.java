package com.anish.insureflow.policy.repository;

import com.anish.insureflow.policy.domain.Policy;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PolicyRepository extends JpaRepository<Policy, UUID> {

    @Query(value = "SELECT nextval('policy_number_seq')", nativeQuery = true)
    long nextPolicyNumber();
}
