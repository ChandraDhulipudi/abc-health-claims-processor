package com.abchealth.claimsprocessor.service;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;

import java.util.List;

public interface ClaimsAdjudicationEngine {

    List<ClaimResult> processBatch(List<ClaimRequest> requests);

    ClaimResult processSingleRealtime(ClaimRequest request);
}