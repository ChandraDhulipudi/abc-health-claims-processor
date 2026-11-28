package com.abchealth.claimsprocessor.dto;

import java.math.BigDecimal;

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

    public ClaimResult() {
    }

    public static ClaimResult error(ClaimRequest req, String rawBilled, String code, String message) {
        ClaimResult res = new ClaimResult();
        res.setPolicyId(req.getPolicyId());
        res.setPolicyHolderId(req.getPolicyHolderId());
        res.setDateOfService(req.getDateOfService());
        res.setCoverageMainCategory(req.getCoverageMainCategory());
        res.setCoverageSubCategory(req.getCoverageSubCategory());
        res.setBilledAmount(req.getBilledAmount());
        res.setErrorCode(code);
        res.setErrorMessage(message);
        return res;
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

    public BigDecimal getPolicyHolderPays() {
        return policyHolderPays;
    }

    public void setPolicyHolderPays(BigDecimal policyHolderPays) {
        this.policyHolderPays = policyHolderPays;
    }

    public BigDecimal getPlanPays() {
        return planPays;
    }

    public void setPlanPays(BigDecimal planPays) {
        this.planPays = planPays;
    }

    public String getRuleUsed() {
        return ruleUsed;
    }

    public void setRuleUsed(String ruleUsed) {
        this.ruleUsed = ruleUsed;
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

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getProcessingMessage() {
        return processingMessage;
    }

    public void setProcessingMessage(String processingMessage) {
        this.processingMessage = processingMessage;
    }
}