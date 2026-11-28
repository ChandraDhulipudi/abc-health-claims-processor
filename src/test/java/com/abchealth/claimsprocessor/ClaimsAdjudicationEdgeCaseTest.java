package com.abchealth.claimsprocessor;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PlanCoverage;
import com.abchealth.claimsprocessor.model.PolicyHolder;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.strategy.BenefitCalculationOutcome;
import com.abchealth.claimsprocessor.service.strategy.BenefitCalculationStrategy;
import com.abchealth.claimsprocessor.service.strategy.BenefitStrategyResolver;
import com.abchealth.claimsprocessor.service.strategy.FlatDollarStrategy;
import com.abchealth.claimsprocessor.service.strategy.NoChargeStrategy;
import com.abchealth.claimsprocessor.service.strategy.PercentageAfterDeductibleStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClaimsAdjudicationEdgeCaseTest {

    private Plan plan;
    private PercentageAfterDeductibleStrategy percentageStrategy;
    private FlatDollarStrategy flatStrategy;
    private NoChargeStrategy noChargeStrategy;
    private ClaimsProcessingService service;

    @BeforeEach
    void setUp() {
        plan = new Plan(
                "P001",
                "Bronze",
                "Family",
                new BigDecimal("962"),
                new BigDecimal("6000"),
                new BigDecimal("12000"));
        percentageStrategy = new PercentageAfterDeductibleStrategy();
        flatStrategy = new FlatDollarStrategy();
        noChargeStrategy = new NoChargeStrategy();

        PlanRepository planRepository = mock(PlanRepository.class);
        PlanCoverageRepository coverageRepository = mock(PlanCoverageRepository.class);
        PolicyHolderRepository policyHolderRepository = mock(PolicyHolderRepository.class);

        when(planRepository.findAll()).thenReturn(List.of(plan));
        when(coverageRepository.findAll()).thenReturn(List.of(
                new PlanCoverage("P001", "Inpatient Hospital Care", "ROOM AND BOARD", "40% AFTER DEDUCTIBLE"),
                new PlanCoverage("P001", "Preventive Care", "ROUTINE PHYSICAL EXAM", "No Charge"),
                new PlanCoverage("P001", "Emergency And Urgent Care", "URGENT CARE VISIT", "40% AFTER DEDUCTIBLE")
        ));
        when(policyHolderRepository.findAll()).thenReturn(List.of(
                new PolicyHolder(
                        "1000011",
                        "100001",
                        "Sam",
                        "Collins",
                        "P001",
                        LocalDate.of(2016, 1, 1),
                        LocalDate.of(2016, 12, 31),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO),
                new PolicyHolder(
                        "1000099",
                        "100009",
                        "Expired",
                        "Member",
                        "P001",
                        LocalDate.of(2016, 1, 1),
                        LocalDate.of(2016, 6, 30),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO)
        ));

        BenefitStrategyResolver resolver = new BenefitStrategyResolver(
                List.<BenefitCalculationStrategy>of(percentageStrategy, flatStrategy, noChargeStrategy));
        service = new ClaimsProcessingService(
                planRepository,
                coverageRepository,
                policyHolderRepository,
                resolver);
    }

    @ParameterizedTest
    @CsvSource({
            "500,1000,100.00,0.00,ANNUAL DEDUCTIBLE (INDIVIDUAL or FAMILY)",
            "6000,5000,60.00,40.00,ANNUAL DEDUCTIBLE (INDIVIDUAL)",
            "5000,12000,60.00,40.00,ANNUAL DEDUCTIBLE (FAMILY)",
            "6000,12000,60.00,40.00,ANNUAL DEDUCTIBLE (INDIVIDUAL)"
    })
    void percentageDeductibleStates(
            String individual,
            String family,
            String holderExpected,
            String planExpected,
            String messagePrefix) {
        BenefitCalculationOutcome outcome = percentageStrategy.calculate(
                new BigDecimal("100.00"),
                "40% AFTER DEDUCTIBLE",
                plan,
                new BigDecimal(individual),
                new BigDecimal(family));

        assertEquals(new BigDecimal(holderExpected), outcome.policyHolderPays());
        assertEquals(new BigDecimal(planExpected), outcome.planPays());
        assertEquals(true, outcome.processingMessage().startsWith(messagePrefix));
    }

    @Test
    void percentageSplitsOddCentsWithHalfUpRounding() {
        BenefitCalculationOutcome outcome = percentageStrategy.calculate(
                new BigDecimal("10.01"),
                "33.33% AFTER DEDUCTIBLE",
                plan,
                new BigDecimal("6000"),
                new BigDecimal("0"));

        assertEquals(new BigDecimal("6.67"), outcome.policyHolderPays());
        assertEquals(new BigDecimal("3.34"), outcome.planPays());
    }

    @ParameterizedTest
    @CsvSource({
            "80.00,120.00,0.00,80.00",
            "120.00,120.00,0.00,120.00",
            "250.00,120.00,130.00,120.00"
    })
    void flatDollarBoundaryCases(
            String billed,
            String flat,
            String holderExpected,
            String planExpected) {
        BenefitCalculationOutcome outcome = flatStrategy.calculate(
                new BigDecimal(billed),
                "$" + flat + " FLAT",
                plan,
                BigDecimal.ZERO,
                BigDecimal.ZERO);

        assertEquals(new BigDecimal(holderExpected), outcome.policyHolderPays());
        assertEquals(new BigDecimal(planExpected), outcome.planPays());
    }

    @Test
    void noChargeLeavesDeductiblesUnchanged() {
        BenefitCalculationOutcome outcome = noChargeStrategy.calculate(
                new BigDecimal("350.00"),
                "NO CHARGE",
                plan,
                new BigDecimal("4000"),
                new BigDecimal("4000"));

        assertEquals(BigDecimal.ZERO.setScale(2), outcome.policyHolderPays());
        assertEquals(new BigDecimal("350.00"), outcome.planPays());
        assertEquals(new BigDecimal("4000.00"), outcome.newIndividualDeductible());
        assertEquals(new BigDecimal("4000.00"), outcome.newFamilyDeductible());
    }

    @Test
    void unknownHolderReturnsE0001() {
        ClaimResult result = service.processBatch(List.of(validRequest("9999999"))).get(0);
        assertEquals("E0001", result.getErrorCode());
        assertEquals("Policy holder does not exist", result.getErrorMessage());
    }

    @Test
    void policyMismatchReturnsE0001() {
        ClaimRequest request = validRequest("1000011");
        request.setPolicyId("WRONG");
        ClaimResult result = service.processBatch(List.of(request)).get(0);
        assertEquals("E0001", result.getErrorCode());
    }

    @Test
    void coverageOutsideStartAndEndReturnsE0002() {
        ClaimRequest before = validRequest("1000011");
        before.setDateOfService("2015-12-31");
        assertEquals("E0002", service.processBatch(List.of(before)).get(0).getErrorCode());

        ClaimRequest after = validRequest("1000099");
        after.setDateOfService("2016-07-01");
        assertEquals("E0002", service.processBatch(List.of(after)).get(0).getErrorCode());
    }

    @ParameterizedTest
    @CsvSource({
            "missing",
            "invalid-date",
            "missing-billed",
            "negative-billed",
            "zero-billed"
    })
    void invalidTransactionDataReturnsE0004(String condition) {
        ClaimRequest request = validRequest("1000011");
        if ("missing".equals(condition)) request.setDateOfService("");
        if ("invalid-date".equals(condition)) request.setDateOfService("not-a-date");
        if ("missing-billed".equals(condition)) request.setBilledAmount(null);
        if ("negative-billed".equals(condition)) request.setBilledAmount(new BigDecimal("-1"));
        if ("zero-billed".equals(condition)) request.setBilledAmount(BigDecimal.ZERO);

        ClaimResult result = service.processBatch(List.of(request)).get(0);
        assertEquals("E0004", result.getErrorCode());
        assertEquals("Invalid transaction data", result.getErrorMessage());
    }

    @Test
    void unknownServiceReturnsE0003() {
        ClaimRequest request = validRequest("1000011");
        request.setCoverageSubCategory("NOT A REAL SERVICE");
        ClaimResult result = service.processBatch(List.of(request)).get(0);
        assertEquals("E0003", result.getErrorCode());
        assertEquals("Service not covered under policy plan", result.getErrorMessage());
    }

    @Test
    void realtimeAccumulatorOverridesAreUsed() {
        ClaimRequest request = validRequest("1000011");
        request.setIndividualAccumulatedDeductible(new BigDecimal("6000"));
        request.setFamilyAccumulatedDeductible(new BigDecimal("5000"));

        ClaimResult result = service.processSingleRealtime(request);

        assertEquals(new BigDecimal("40.00"), result.getPlanPays());
        assertEquals(new BigDecimal("60.00"), result.getPolicyHolderPays());
        assertEquals(new BigDecimal("6060.00"), result.getIndividualAccumulatedDeductible());
    }

    private ClaimRequest validRequest(String holderId) {
        return ClaimRequest.builder()
                .policyId(holderId.equals("1000099") ? "100009" : "100001")
                .policyHolderId(holderId)
                .dateOfService("2016-05-08")
                .coverageMainCategory("Inpatient Hospital Care")
                .coverageSubCategory("ROOM AND BOARD")
                .billedAmount(new BigDecimal("100"))
                .build();
    }
}
