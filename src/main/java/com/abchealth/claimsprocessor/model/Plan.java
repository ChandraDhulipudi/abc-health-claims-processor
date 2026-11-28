package com.abchealth.claimsprocessor.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Plan {

    @Id
    private String planId;
    private String planName;
    private String coverageType;
    private BigDecimal monthlyPremium;
    private BigDecimal individualDeductible;
    private BigDecimal familyDeductible;
}