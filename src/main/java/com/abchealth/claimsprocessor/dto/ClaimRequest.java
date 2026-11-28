package com.abchealth.claimsprocessor.dto;

import java.math.BigDecimal;

public class ClaimRequest {
    private String policyId;
    private String policyHolderId;
    private String dateOfService;
    private String coverageMainCategory;
    private String coverageSubCategory;
    private BigDecimal billedAmount;

    // Optional fields for stateless Real-Time REST API requests
    private BigDecimal individualAccumulatedDeductible;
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