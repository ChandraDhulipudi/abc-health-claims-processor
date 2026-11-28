package com.abchealth.claimsprocessor.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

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

    public ClaimRequest() {
    }

    public String getPolicyId() {
        return policyId;
    }

    public void setPolicyId(String policyId) {
        this.policyId = policyId;
    }

    public String getPolicyHolderId() {
        return policyHolderId;
    }

    public void setPolicyHolderId(String policyHolderId) {
        this.policyHolderId = policyHolderId;
    }

    public String getDateOfService() {
        return dateOfService;
    }

    public void setDateOfService(String dateOfService) {
        this.dateOfService = dateOfService;
    }

    public String getCoverageMainCategory() {
        return coverageMainCategory;
    }

    public void setCoverageMainCategory(String coverageMainCategory) {
        this.coverageMainCategory = coverageMainCategory;
    }

    public String getCoverageSubCategory() {
        return coverageSubCategory;
    }

    public void setCoverageSubCategory(String coverageSubCategory) {
        this.coverageSubCategory = coverageSubCategory;
    }

    public BigDecimal getBilledAmount() {
        return billedAmount;
    }

    public void setBilledAmount(BigDecimal billedAmount) {
        this.billedAmount = billedAmount;
    }

    public BigDecimal getIndividualAccumulatedDeductible() {
        return individualAccumulatedDeductible;
    }

    public void setIndividualAccumulatedDeductible(BigDecimal individualAccumulatedDeductible) {
        this.individualAccumulatedDeductible = individualAccumulatedDeductible;
    }

    public BigDecimal getFamilyAccumulatedDeductible() {
        return familyAccumulatedDeductible;
    }

    public void setFamilyAccumulatedDeductible(BigDecimal familyAccumulatedDeductible) {
        this.familyAccumulatedDeductible = familyAccumulatedDeductible;
    }
}