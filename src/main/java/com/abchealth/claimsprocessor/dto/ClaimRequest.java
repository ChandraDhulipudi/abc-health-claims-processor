package com.abchealth.claimsprocessor.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Medical claim transaction request payload")
public class ClaimRequest {

    @Schema(description = "Family/Group Policy ID", example = "100001")
    private String policyId;

    @Schema(description = "Individual Policy Holder ID", example = "1000011")
    private String policyHolderId;

    @Schema(description = "Date of medical service (YYYY-MM-DD)", example = "2016-05-08")
    private String dateOfService;

    @Schema(description = "Primary service category", example = "Inpatient Hospital Care")
    private String coverageMainCategory;

    @Schema(description = "Specific service sub-category", example = "ROOM AND BOARD")
    private String coverageSubCategory;

    @Schema(description = "Total billed amount in USD", example = "1000.00")
    private BigDecimal billedAmount;

    @Schema(description = "Optional current individual accumulated deductible (for stateless real-time API calls)", example = "6000.00")
    private BigDecimal individualAccumulatedDeductible;

    @Schema(description = "Optional current family accumulated deductible (for stateless real-time API calls)", example = "6000.00")
    private BigDecimal familyAccumulatedDeductible;
}