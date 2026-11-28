package com.abchealth.claimsprocessor.repository;

import com.abchealth.claimsprocessor.model.PlanCoverage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PlanCoverageRepository extends JpaRepository<PlanCoverage, Long> {
    List<PlanCoverage> findByPlanIdIgnoreCaseAndMainCategoryIgnoreCase(String planId, String mainCategory);
}