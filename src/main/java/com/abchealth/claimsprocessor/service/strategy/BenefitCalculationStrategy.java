package com.abchealth.claimsprocessor.service.strategy;

import com.abchealth.claimsprocessor.model.Plan;

import java.math.BigDecimal;

public interface BenefitCalculationStrategy {

    boolean supports(String ruleText);

    BenefitCalculationOutcome calculate(
            BigDecimal billedAmount,
            String ruleText,
            Plan plan,
            BigDecimal currentIndDeductible,
            BigDecimal currentFamDeductible
    );
}