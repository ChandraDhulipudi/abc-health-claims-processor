package com.abchealth.claimsprocessor.service.strategy;

import com.abchealth.claimsprocessor.model.Plan;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FlatDollarStrategy implements BenefitCalculationStrategy {

    private static final Pattern FLAT_PATTERN = Pattern.compile("^\\$(\\d+(?:\\.\\d+)?)\\s*FLAT$", Pattern.CASE_INSENSITIVE);

    @Override
    public boolean supports(String ruleText) {
        return ruleText != null && FLAT_PATTERN.matcher(ruleText.trim()).matches();
    }

    @Override
    public BenefitCalculationOutcome calculate(BigDecimal billedAmount,
                                               String ruleText,
                                               Plan plan,
                                               BigDecimal currentIndDeductible,
                                               BigDecimal currentFamDeductible) {
        Matcher matcher = FLAT_PATTERN.matcher(ruleText.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid flat dollar rule: " + ruleText);
        }

        BigDecimal flatBenefit = new BigDecimal(matcher.group(1)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal billed = billedAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal planPays = billed.min(flatBenefit);
        BigDecimal holderPays = billed.subtract(planPays);

        BigDecimal newInd = currentIndDeductible.add(holderPays).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newFam = currentFamDeductible.add(holderPays).setScale(2, RoundingMode.HALF_UP);

        return new BenefitCalculationOutcome(
                holderPays,
                planPays,
                newInd,
                newFam,
                "Flat dollar coverage - plan pays $" + planPays.stripTrailingZeros().toPlainString() + " regardless of deductible"
        );
    }
}