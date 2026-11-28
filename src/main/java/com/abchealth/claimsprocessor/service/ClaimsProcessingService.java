package com.abchealth.claimsprocessor.service;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PlanCoverage;
import com.abchealth.claimsprocessor.model.PolicyHolder;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ClaimsProcessingService {

    private static final Pattern PERCENT_PATTERN = Pattern.compile("^(\\d+(?:\\.\\d+)?)%\\s+AFTER\\s+DEDUCTIBLE$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FLAT_PATTERN = Pattern.compile("^\\$(\\d+(?:\\.\\d+)?)\\s+FLAT$", Pattern.CASE_INSENSITIVE);

    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;

    public ClaimsProcessingService(PlanRepository planRepository,
                                   PlanCoverageRepository coverageRepository,
                                   PolicyHolderRepository policyHolderRepository) {
        this.planRepository = planRepository;
        this.coverageRepository = coverageRepository;
        this.policyHolderRepository = policyHolderRepository;
    }

    /**
     * Batch processing: loads a fresh in-memory snapshot of all policy holders so repeated
     * CSV uploads or CLI runs always start cleanly from the baseline 2016 deductibles.
     */
    public List<ClaimResult> processBatch(List<ClaimRequest> requests) {
        Map<String, PolicyHolder> holdersById = new HashMap<>();
        Map<String, BigDecimal> familyAccumByPolicyId = new HashMap<>();

        for (PolicyHolder ph : policyHolderRepository.findAll()) {
            PolicyHolder copy = new PolicyHolder(
                    ph.getPolicyHolderId(), ph.getPolicyId(), ph.getFirstName(), ph.getLastName(),
                    ph.getPlanId(), ph.getCoverageStartDate(), ph.getCoverageEndDate(),
                    ph.getIndividualAccumulatedDeductible(), ph.getFamilyAccumulatedDeductible()
            );
            holdersById.put(copy.getPolicyHolderId(), copy);
            familyAccumByPolicyId.putIfAbsent(copy.getPolicyId(), copy.getFamilyAccumulatedDeductible());
        }

        List<ClaimResult> results = new ArrayList<>(requests.size());
        for (ClaimRequest req : requests) {
            results.add(evaluateSingle(req, holdersById, familyAccumByPolicyId, false));
        }
        return results;
    }

    /**
     * Real-time single claim processing: uses the deductible balances supplied in the request
     * (or falls back to the stored baseline if omitted).
     */
    public ClaimResult processSingleRealtime(ClaimRequest req) {
        Map<String, PolicyHolder> holdersById = new HashMap<>();
        Map<String, BigDecimal> familyAccumByPolicyId = new HashMap<>();

        if (req.getPolicyHolderId() != null) {
            policyHolderRepository.findById(req.getPolicyHolderId().trim()).ifPresent(ph -> {
                BigDecimal ind = req.getIndividualAccumulatedDeductible() != null
                        ? req.getIndividualAccumulatedDeductible()
                        : ph.getIndividualAccumulatedDeductible();
                BigDecimal fam = req.getFamilyAccumulatedDeductible() != null
                        ? req.getFamilyAccumulatedDeductible()
                        : ph.getFamilyAccumulatedDeductible();

                PolicyHolder copy = new PolicyHolder(
                        ph.getPolicyHolderId(), ph.getPolicyId(), ph.getFirstName(), ph.getLastName(),
                        ph.getPlanId(), ph.getCoverageStartDate(), ph.getCoverageEndDate(), ind, fam
                );
                holdersById.put(copy.getPolicyHolderId(), copy);
                familyAccumByPolicyId.put(copy.getPolicyId(), fam);
            });
        }

        return evaluateSingle(req, holdersById, familyAccumByPolicyId, true);
    }

    private ClaimResult evaluateSingle(ClaimRequest req,
                                       Map<String, PolicyHolder> holdersById,
                                       Map<String, BigDecimal> familyAccumByPolicyId,
                                       boolean isRealtime) {
        String policyId = safeTrim(req.getPolicyId());
        String holderId = safeTrim(req.getPolicyHolderId());
        String dateStr = safeTrim(req.getDateOfService());
        String mainCat = safeTrim(req.getCoverageMainCategory());
        String subCat = safeTrim(req.getCoverageSubCategory());
        BigDecimal billed = req.getBilledAmount();

        // 1. Validate Policy Holder existence first (matches E0001 in sample data)
        if (holderId.isEmpty() || !holdersById.containsKey(holderId)) {
            return ClaimResult.error(req, null, "E0001", "Policy holder does not exist");
        }
        PolicyHolder holder = holdersById.get(holderId);
        if (!policyId.isEmpty() && !holder.getPolicyId().equals(policyId)) {
            return ClaimResult.error(req, null, "E0001", "Policy holder does not belong to specified PolicyId");
        }

        // 2. Validate basic input fields
        if (dateStr.isEmpty() || mainCat.isEmpty() || subCat.isEmpty() || billed == null || billed.compareTo(BigDecimal.ZERO) < 0) {
            return ClaimResult.error(req, null, "E0004", "Invalid or missing transaction fields");
        }

        LocalDate serviceDate;
        try {
            serviceDate = LocalDate.parse(dateStr.substring(0, 10));
        } catch (DateTimeParseException | IndexOutOfBoundsException e) {
            return ClaimResult.error(req, null, "E0004", "Invalid Date of service format (expected YYYY-MM-DD)");
        }

        // 3. Validate Active Coverage Dates
        if (holder.getCoverageStartDate() != null && serviceDate.isBefore(holder.getCoverageStartDate())) {
            return ClaimResult.error(req, null, "E0002", "Service date is before coverage start date");
        }
        if (holder.getCoverageEndDate() != null && serviceDate.isAfter(holder.getCoverageEndDate())) {
            return ClaimResult.error(req, null, "E0002", "Policy coverage expired before service date");
        }

        // 4. Lookup Plan & Coverage Rule
        Plan plan = planRepository.findById(holder.getPlanId())
                .orElseThrow(() -> new IllegalStateException("Plan not found: " + holder.getPlanId()));

        String ruleText = resolveCoverageRule(holder.getPlanId(), mainCat, subCat);
        if (ruleText == null) {
            return ClaimResult.error(req, null, "E0003", "Coverage category or sub-category not found in plan");
        }

        // 5. Calculate Split & Update Deductibles
        BigDecimal billedScaled = billed.setScale(2, RoundingMode.HALF_UP);
        BigDecimal indAccum = holder.getIndividualAccumulatedDeductible().setScale(2, RoundingMode.HALF_UP);
        BigDecimal famAccum = familyAccumByPolicyId.get(holder.getPolicyId()).setScale(2, RoundingMode.HALF_UP);

        BigDecimal holderPays;
        BigDecimal planPays;
        String processingMessage;

        Matcher pctMatcher = PERCENT_PATTERN.matcher(ruleText);
        Matcher flatMatcher = FLAT_PATTERN.matcher(ruleText);

        if ("No Charge".equalsIgnoreCase(ruleText)) {
            holderPays = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            planPays = billedScaled;
            processingMessage = "Preventive Care - No Charge to policyholder";
        } else if (flatMatcher.matches()) {
            BigDecimal flatBenefit = new BigDecimal(flatMatcher.group(1)).setScale(2, RoundingMode.HALF_UP);
            planPays = billedScaled.min(flatBenefit);
            holderPays = billedScaled.subtract(planPays).setScale(2, RoundingMode.HALF_UP);
            indAccum = indAccum.add(holderPays);
            famAccum = famAccum.add(holderPays);
            processingMessage = "Flat dollar coverage - plan pays $" + flatBenefit.stripTrailingZeros().toPlainString() + " regardless of deductible";
        } else if (pctMatcher.matches()) {
            BigDecimal pct = new BigDecimal(pctMatcher.group(1));
            boolean indMet = indAccum.compareTo(plan.getIndividualDeductible()) >= 0;
            boolean famMet = famAccum.compareTo(plan.getFamilyDeductible()) >= 0;

            if (!indMet && !famMet) {
                holderPays = billedScaled;
                planPays = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                processingMessage = "ANNUAL DEDUCTIBLE (INDIVIDUAL or FAMILY) not met, plan pays 0%";
            } else {
                planPays = billedScaled.multiply(pct)
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                holderPays = billedScaled.subtract(planPays).setScale(2, RoundingMode.HALF_UP);
                String metType = indMet ? "INDIVIDUAL" : "FAMILY";
                processingMessage = "ANNUAL DEDUCTIBLE (" + metType + ") met, plan pays " + pct.stripTrailingZeros().toPlainString() + "%";
            }
            indAccum = indAccum.add(holderPays);
            famAccum = famAccum.add(holderPays);
        } else {
            return ClaimResult.error(req, null, "E0003", "Unsupported coverage rule format: " + ruleText);
        }

        holder.setIndividualAccumulatedDeductible(indAccum);
        familyAccumByPolicyId.put(holder.getPolicyId(), famAccum);

        ClaimResult result = new ClaimResult();
        result.setPolicyId(holder.getPolicyId());
        result.setPolicyHolderId(holder.getPolicyHolderId());
        result.setDateOfService(serviceDate.toString());
        result.setCoverageMainCategory(mainCat);
        result.setCoverageSubCategory(subCat);
        result.setBilledAmount(billedScaled);
        result.setPolicyHolderPays(holderPays);
        result.setPlanPays(planPays);
        result.setRuleUsed(ruleText);
        result.setIndividualAccumulatedDeductible(indAccum);
        result.setFamilyAccumulatedDeductible(famAccum);
        result.setProcessingMessage(processingMessage);
        return result;
    }

    private String resolveCoverageRule(String planId, String mainCat, String subCat) {
        List<PlanCoverage> candidates = coverageRepository.findByPlanIdIgnoreCaseAndMainCategoryIgnoreCase(planId, mainCat);
        String targetSub = subCat.trim().toUpperCase();

        for (PlanCoverage pc : candidates) {
            String storedSub = pc.getSubCategory().trim().toUpperCase();
            if (storedSub.equals(targetSub)) {
                return pc.getRuleText();
            }
            // Handle comma-separated sub-categories like "ROOM AND BOARD, SURGERY, ..." or "ROUTINE PHYSICAL EXAM, MAMMOGRAMS, ETC."
            String[] tokens = storedSub.split(",");
            for (String token : tokens) {
                if (token.trim().equals(targetSub)) {
                    return pc.getRuleText();
                }
            }
        }
        return null;
    }

    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }
}