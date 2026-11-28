package com.abchealth.claimsprocessor.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "policy_holders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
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

    public PolicyHolder(PolicyHolder source) {
        this(
                source.policyHolderId,
                source.policyId,
                source.firstName,
                source.lastName,
                source.planId,
                source.coverageStartDate,
                source.coverageEndDate,
                source.individualAccumulatedDeductible,
                source.familyAccumulatedDeductible
        );
    }
}