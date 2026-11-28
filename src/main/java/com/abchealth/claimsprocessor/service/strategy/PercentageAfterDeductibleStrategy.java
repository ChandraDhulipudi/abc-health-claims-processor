package com.abchealth.claimsprocessor.service.strategy;

import com.abchealth.claimsprocessor.model.Plan;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PercentageAfterDeductibleStrategy implements BenefitCalculationStrategy {

    private static final Pattern PCT_PATTERN = Pattern.compile("^(\\d+(?:\\.\\d+)?)%\\s*AFTER\\s*DEDUCTIBLE$", Pattern.CASE_INSENSITIVE);

    @Override
    public boolean supports(String ruleText) {
        return ruleText != null && PCT_PATTERN.matcher(ruleText.trim()).matches();
    }

    @Override
    public BenefitCalculationOutcome calculate(BigDecimal billedAmount,
                                               String ruleText,
                                               Plan plan,
                                               BigDecimal currentIndDeductible,
                                               BigDecimal currentFamDeductible) {
        Matcher matcher = PCT_PATTERN.matcher(ruleText.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid percentage after deductible rule: " + ruleText);
        }

        BigDecimal coinsurancePct = new BigDecimal(matcher.group(1));
        BigDecimal billed = billedAmount.setScale(2, RoundingMode.HALF_UP);

        boolean individualMet = currentIndDeductible.compareTo(plan.getIndividualDeductible()) >= 0;
        boolean familyMet = currentFamDeductible.compareTo(plan.getFamilyDeductible()) >= 0;
        boolean deductibleMet = individualMet || familyMet;

        BigDecimal planPays;
        BigDecimal holderPays;
        String message;

        if (!deductibleMet) {
            planPays = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            holderPays = billed;
            message = "ANNUAL DEDUCTIBLE (INDIVIDUAL or FAMILY) not met, plan pays 0%";
        } else {
            planPays = billed.multiply(coinsurancePct)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            holderPays = billed.subtract(planPays);
            String metType = individualMet ? "INDIVIDUAL" : "FAMILY";
            message = "ANNUAL DEDUCTIBLE (" + metType + ") met, plan pays "
                    + coinsurancePct.stripTrailingZeros().toPlainString() + "%";
        }

        BigDecimal newInd = currentIndDeductible.add(holderPays).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newFam = currentFamDeductible.add(holderPays).setScale(2, RoundingMode.HALF_UP);

        return new BenefitCalculationOutcome(holderPays, planPays, newInd, newFam, message);
    }
}