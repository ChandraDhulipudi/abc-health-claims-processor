package com.abchealth.claimsprocessor.service.strategy;

import java.math.BigDecimal;

public record BenefitCalculationOutcome(
        BigDecimal policyHolderPays,
        BigDecimal planPays,
        BigDecimal newIndividualDeductible,
        BigDecimal newFamilyDeductible,
        String processingMessage
) {
}