package com.abchealth.claimsprocessor.service;

import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PlanCoverage;
import com.abchealth.claimsprocessor.model.PolicyHolder;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public class AdjudicationContext {

    private final Map<String, Plan> plansById;
    private final Map<String, List<PlanCoverage>> coveragesByPlanAndMain;
    private final Map<String, PolicyHolder> holdersById;
    private final Map<String, BigDecimal> familyAccumByPolicyId;

    public AdjudicationContext(List<Plan> plans,
                               List<PlanCoverage> coverages,
                               List<PolicyHolder> holders) {
        this.plansById = plans.stream()
                .collect(Collectors.toMap(p -> normalizeKey(p.getPlanId()), Function.identity()));

        this.coveragesByPlanAndMain = coverages.stream()
                .collect(Collectors.groupingBy(c -> buildCategoryKey(c.getPlanId(), c.getMainCategory())));

        this.holdersById = new HashMap<>();
        this.familyAccumByPolicyId = new HashMap<>();

        for (PolicyHolder source : holders) {
            PolicyHolder snapshot = new PolicyHolder(source);
            holdersById.put(normalizeKey(snapshot.getPolicyHolderId()), snapshot);
            familyAccumByPolicyId.merge(
                    normalizeKey(snapshot.getPolicyId()),
                    snapshot.getFamilyAccumulatedDeductible(),
                    BigDecimal::max
            );
        }
    }

    public Optional<PolicyHolder> findHolder(String policyHolderId) {
        if (policyHolderId == null) return Optional.empty();
        return Optional.ofNullable(holdersById.get(normalizeKey(policyHolderId)));
    }

    public Optional<Plan> findPlan(String planId) {
        if (planId == null) return Optional.empty();
        return Optional.ofNullable(plansById.get(normalizeKey(planId)));
    }

    public Optional<String> findCoverageRule(String planId, String mainCategory, String subCategory) {
        if (planId == null || mainCategory == null || subCategory == null) {
            return Optional.empty();
        }
        List<PlanCoverage> candidates = coveragesByPlanAndMain.getOrDefault(
                buildCategoryKey(planId, mainCategory), List.of()
        );
        String targetSub = subCategory.trim().toUpperCase();

        for (PlanCoverage cov : candidates) {
            for (String token : cov.getSubCategory().split(",")) {
                if (token.trim().equalsIgnoreCase(targetSub)) {
                    return Optional.of(cov.getRuleText());
                }
            }
        }
        return Optional.empty();
    }

    public BigDecimal getFamilyAccumulated(String policyId) {
        return familyAccumByPolicyId.getOrDefault(normalizeKey(policyId), BigDecimal.ZERO);
    }

    public void updateAccumulators(PolicyHolder holder, BigDecimal newIndDed, BigDecimal newFamDed) {
        holder.setIndividualAccumulatedDeductible(newIndDed);
        holder.setFamilyAccumulatedDeductible(newFamDed);
        familyAccumByPolicyId.put(normalizeKey(holder.getPolicyId()), newFamDed);
    }

    private static String buildCategoryKey(String planId, String mainCategory) {
        return normalizeKey(planId) + "::" + normalizeKey(mainCategory);
    }

    private static String normalizeKey(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase();
    }
}