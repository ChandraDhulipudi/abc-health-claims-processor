package com.abchealth.claimsprocessor.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "plan_coverages")
@Getter
@Setter
@NoArgsConstructor
public class PlanCoverage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String planId;
    private String mainCategory;
    private String subCategory;
    private String ruleText;

    public PlanCoverage(String planId, String mainCategory, String subCategory, String ruleText) {
        this.planId = planId;
        this.mainCategory = mainCategory;
        this.subCategory = subCategory;
        this.ruleText = ruleText;
    }
}