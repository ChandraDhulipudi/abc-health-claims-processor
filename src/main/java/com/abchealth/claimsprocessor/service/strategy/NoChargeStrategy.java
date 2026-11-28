package com.abchealth.claimsprocessor.service.strategy;

import com.abchealth.claimsprocessor.model.Plan;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class NoChargeStrategy implements BenefitCalculationStrategy {

    @Override
    public boolean supports(String ruleText) {
        return ruleText != null && "NO CHARGE".equalsIgnoreCase(ruleText.trim());
    }

    @Override
    public BenefitCalculationOutcome calculate(BigDecimal billedAmount,
                                               String ruleText,
                                               Plan plan,
                                               BigDecimal currentIndDeductible,
                                               BigDecimal currentFamDeductible) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal billed = billedAmount.setScale(2, RoundingMode.HALF_UP);

        return new BenefitCalculationOutcome(
                zero,
                billed,
                currentIndDeductible.setScale(2, RoundingMode.HALF_UP),
                currentFamDeductible.setScale(2, RoundingMode.HALF_UP),
                "Preventive Care - No Charge to policyholder"
        );
    }
}