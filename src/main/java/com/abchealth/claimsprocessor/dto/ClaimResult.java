package com.abchealth.claimsprocessor.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClaimResult {

    private String policyId;
    private String policyHolderId;
    private String dateOfService;
    private String coverageMainCategory;
    private String coverageSubCategory;
    private BigDecimal billedAmount;
    private BigDecimal policyHolderPays;
    private BigDecimal planPays;
    private String ruleUsed;
    private BigDecimal individualAccumulatedDeductible;
    private BigDecimal familyAccumulatedDeductible;
    private String errorCode;
    private String errorMessage;
    private String processingMessage;

    public static ClaimResult error(ClaimRequest req, String code, String message) {
        return ClaimResult.builder()
                .policyId(req.getPolicyId())
                .policyHolderId(req.getPolicyHolderId())
                .dateOfService(req.getDateOfService())
                .coverageMainCategory(req.getCoverageMainCategory())
                .coverageSubCategory(req.getCoverageSubCategory())
                .billedAmount(req.getBilledAmount())
                .errorCode(code)
                .errorMessage(message)
                .build();
    }
}