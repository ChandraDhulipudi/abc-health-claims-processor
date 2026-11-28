package com.abchealth.claimsprocessor.service.strategy;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class BenefitStrategyResolver {

    private final List<BenefitCalculationStrategy> strategies;

    public BenefitCalculationStrategy resolve(String ruleText) {
        return strategies.stream()
                .filter(strategy -> strategy.supports(ruleText))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No calculation strategy registered for rule: " + ruleText));
    }
}