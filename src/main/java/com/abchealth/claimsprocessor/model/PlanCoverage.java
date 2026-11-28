package com.abchealth.claimsprocessor.model;

import jakarta.persistence.*;

@Entity
@Table(name = "plan_coverages")
public class PlanCoverage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String planId;
    private String mainCategory;
    private String subCategory;
    private String ruleText;

    public PlanCoverage() {
    }

    public PlanCoverage(String planId, String mainCategory, String subCategory, String ruleText) {
        this.planId = planId;
        this.mainCategory = mainCategory;
        this.subCategory = subCategory;
        this.ruleText = ruleText;
    }

    public Long getId() {
        return id;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getMainCategory() {
        return mainCategory;
    }

    public void setMainCategory(String mainCategory) {
        this.mainCategory = mainCategory;
    }

    public String getSubCategory() {
        return subCategory;
    }

    public void setSubCategory(String subCategory) {
        this.subCategory = subCategory;
    }

    public String getRuleText() {
        return ruleText;
    }

    public void setRuleText(String ruleText) {
        this.ruleText = ruleText;
    }
}