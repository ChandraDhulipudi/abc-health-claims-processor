package com.abchealth.claimsprocessor.repository;

import com.abchealth.claimsprocessor.model.PolicyHolder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PolicyHolderRepository extends JpaRepository<PolicyHolder, String> {
    List<PolicyHolder> findByPolicyId(String policyId);
}