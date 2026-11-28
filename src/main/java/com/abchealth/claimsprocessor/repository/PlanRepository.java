package com.abchealth.claimsprocessor.repository;

import com.abchealth.claimsprocessor.model.Plan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, String> {
}