package com.abchealth.claimsprocessor.service;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PolicyHolder;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import com.abchealth.claimsprocessor.service.strategy.BenefitCalculationOutcome;
import com.abchealth.claimsprocessor.service.strategy.BenefitCalculationStrategy;
import com.abchealth.claimsprocessor.service.strategy.BenefitStrategyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ClaimsProcessingService implements ClaimsAdjudicationEngine {

    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;
    private final BenefitStrategyResolver strategyResolver;

    @Override
    public List<ClaimResult> processBatch(List<ClaimRequest> requests) {
        AdjudicationContext context = buildContext();
        List<ClaimResult> results = new ArrayList<>(requests.size());
        for (ClaimRequest request : requests) {
            results.add(adjudicate(request, context));
        }
        return results;
    }

    @Override
    public ClaimResult processSingleRealtime(ClaimRequest request) {
        AdjudicationContext context = buildContext();
        context.findHolder(request.getPolicyHolderId()).ifPresent(holder -> {
            BigDecimal ind = request.getIndividualAccumulatedDeductible() != null
                    ? request.getIndividualAccumulatedDeductible()
                    : holder.getIndividualAccumulatedDeductible();
            BigDecimal fam = request.getFamilyAccumulatedDeductible() != null
                    ? request.getFamilyAccumulatedDeductible()
                    : context.getFamilyAccumulated(holder.getPolicyId());
            context.updateAccumulators(holder, ind, fam);
        });
        return adjudicate(request, context);
    }

    private AdjudicationContext buildContext() {
        return new AdjudicationContext(
                planRepository.findAll(),
                coverageRepository.findAll(),
                policyHolderRepository.findAll()
        );
    }

    private ClaimResult adjudicate(ClaimRequest req, AdjudicationContext context) {
        if (isBlank(req.getPolicyHolderId())) {
            return ClaimResult.error(req, "E0001", "Policy holder does not exist");
        }

        Optional<PolicyHolder> holderOpt = context.findHolder(req.getPolicyHolderId());
        if (holderOpt.isEmpty()) {
            return ClaimResult.error(req, "E0001", "Policy holder does not exist");
        }

        PolicyHolder holder = holderOpt.get();
        if (!isBlank(req.getPolicyId()) && !holder.getPolicyId().equalsIgnoreCase(req.getPolicyId().trim())) {
            return ClaimResult.error(req, "E0001", "Policy holder does not exist");
        }

        if (isBlank(req.getDateOfService()) || req.getBilledAmount() == null
                || req.getBilledAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return ClaimResult.error(req, "E0004", "Invalid transaction data");
        }

        LocalDate serviceDate;
        try {
            serviceDate = LocalDate.parse(req.getDateOfService().trim());
        } catch (DateTimeParseException ex) {
            return ClaimResult.error(req, "E0004", "Invalid transaction data");
        }

        if (serviceDate.isBefore(holder.getCoverageStartDate())
                || (holder.getCoverageEndDate() != null && serviceDate.isAfter(holder.getCoverageEndDate()))) {
            return ClaimResult.error(req, "E0002", "Policy holder not covered on date of service");
        }

        Optional<String> ruleOpt = context.findCoverageRule(
                holder.getPlanId(), req.getCoverageMainCategory(), req.getCoverageSubCategory());
        if (ruleOpt.isEmpty()) {
            return ClaimResult.error(req, "E0003", "Service not covered under policy plan");
        }

        Plan plan = context.findPlan(holder.getPlanId())
                .orElseThrow(() -> new IllegalStateException("Missing plan definition: " + holder.getPlanId()));

        String ruleText = ruleOpt.get();
        BenefitCalculationStrategy strategy = strategyResolver.resolve(ruleText);
        BenefitCalculationOutcome outcome = strategy.calculate(
                req.getBilledAmount(),
                ruleText,
                plan,
                holder.getIndividualAccumulatedDeductible(),
                context.getFamilyAccumulated(holder.getPolicyId())
        );

        context.updateAccumulators(holder, outcome.newIndividualDeductible(), outcome.newFamilyDeductible());

        return ClaimResult.builder()
                .policyId(holder.getPolicyId())
                .policyHolderId(holder.getPolicyHolderId())
                .dateOfService(req.getDateOfService().trim())
                .coverageMainCategory(req.getCoverageMainCategory().trim())
                .coverageSubCategory(req.getCoverageSubCategory().trim())
                .billedAmount(req.getBilledAmount())
                .policyHolderPays(outcome.policyHolderPays())
                .planPays(outcome.planPays())
                .ruleUsed(ruleText)
                .individualAccumulatedDeductible(outcome.newIndividualDeductible())
                .familyAccumulatedDeductible(outcome.newFamilyDeductible())
                .processingMessage(outcome.processingMessage())
                .build();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}