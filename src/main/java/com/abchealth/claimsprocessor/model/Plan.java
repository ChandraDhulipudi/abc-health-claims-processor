package com.abchealth.claimsprocessor.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "plans")
public class Plan {

    @Id
    private String planId;
    private String planName;
    private String coverageType;
    private BigDecimal estimatedPremium;
    private BigDecimal individualDeductible;
    private BigDecimal familyDeductible;

    public Plan() {
    }

    public Plan(String planId, String planName, String coverageType, BigDecimal estimatedPremium,
            BigDecimal individualDeductible, BigDecimal familyDeductible) {
        this.planId = planId;
        this.planName = planName;
        this.coverageType = coverageType;
        this.estimatedPremium = estimatedPremium;
        this.individualDeductible = individualDeductible;
        this.familyDeductible = familyDeductible;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getPlanName() {
        return planName;
    }

    public void setPlanName(String planName) {
        this.planName = planName;
    }

    public String getCoverageType() {
        return coverageType;
    }

    public void setCoverageType(String coverageType) {
        this.coverageType = coverageType;
    }

    public BigDecimal getEstimatedPremium() {
        return estimatedPremium;
    }

    public void setEstimatedPremium(BigDecimal estimatedPremium) {
        this.estimatedPremium = estimatedPremium;
    }

    public BigDecimal getIndividualDeductible() {
        return individualDeductible;
    }

    public void setIndividualDeductible(BigDecimal individualDeductible) {
        this.individualDeductible = individualDeductible;
    }

    public BigDecimal getFamilyDeductible() {
        return familyDeductible;
    }

    public void setFamilyDeductible(BigDecimal familyDeductible) {
        this.familyDeductible = familyDeductible;
    }
}