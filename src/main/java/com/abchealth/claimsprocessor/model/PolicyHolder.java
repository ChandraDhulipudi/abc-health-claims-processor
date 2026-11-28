package com.abchealth.claimsprocessor.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "policy_holders")
public class PolicyHolder {

    @Id
    private String policyHolderId;
    private String policyId;
    private String firstName;
    private String lastName;
    private String planId;
    private LocalDate coverageStartDate;
    private LocalDate coverageEndDate;
    private BigDecimal individualAccumulatedDeductible;
    private BigDecimal familyAccumulatedDeductible;

    public PolicyHolder() {
    }

    public PolicyHolder(String policyHolderId, String policyId, String firstName, String lastName,
            String planId, LocalDate coverageStartDate, LocalDate coverageEndDate,
            BigDecimal individualAccumulatedDeductible, BigDecimal familyAccumulatedDeductible) {
        this.policyHolderId = policyHolderId;
        this.policyId = policyId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.planId = planId;
        this.coverageStartDate = coverageStartDate;
        this.coverageEndDate = coverageEndDate;
        this.individualAccumulatedDeductible = individualAccumulatedDeductible;
        this.familyAccumulatedDeductible = familyAccumulatedDeductible;
    }

    public String getPolicyHolderId() {
        return policyHolderId;
    }

    public void setPolicyHolderId(String policyHolderId) {
        this.policyHolderId = policyHolderId;
    }

    public String getPolicyId() {
        return policyId;
    }

    public void setPolicyId(String policyId) {
        this.policyId = policyId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public LocalDate getCoverageStartDate() {
        return coverageStartDate;
    }

    public void setCoverageStartDate(LocalDate coverageStartDate) {
        this.coverageStartDate = coverageStartDate;
    }

    public LocalDate getCoverageEndDate() {
        return coverageEndDate;
    }

    public void setCoverageEndDate(LocalDate coverageEndDate) {
        this.coverageEndDate = coverageEndDate;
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