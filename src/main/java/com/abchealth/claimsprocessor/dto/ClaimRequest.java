package com.abchealth.claimsprocessor.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Medical claim transaction request payload")
public class ClaimRequest {

    @Schema(description = "Family/Group Policy ID", example = "100001")
    @Size(max = 64)
    private String policyId;

    @Schema(description = "Individual Policy Holder ID", example = "1000011")
    @NotBlank
    @Size(max = 64)
    private String policyHolderId;

    @Schema(description = "Date of medical service (YYYY-MM-DD)", example = "2016-05-08")
    @NotBlank
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}")
    private String dateOfService;

    @Schema(description = "Primary service category", example = "Inpatient Hospital Care")
    @NotBlank
    @Size(max = 128)
    private String coverageMainCategory;

    @Schema(description = "Specific service sub-category", example = "ROOM AND BOARD")
    @NotBlank
    @Size(max = 256)
    private String coverageSubCategory;

    @Schema(description = "Total billed amount in USD", example = "1000.00")
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal billedAmount;

    @Schema(description = "Optional current individual accumulated deductible (for stateless real-time API calls)", example = "6000.00")
    @DecimalMin("0.00")
    private BigDecimal individualAccumulatedDeductible;

    @Schema(description = "Optional current family accumulated deductible (for stateless real-time API calls)", example = "6000.00")
    @DecimalMin("0.00")
    private BigDecimal familyAccumulatedDeductible;
}