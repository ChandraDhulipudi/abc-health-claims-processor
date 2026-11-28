package com.abchealth.claimsprocessor;

import com.abchealth.claimsprocessor.controller.ClaimsController;
import com.abchealth.claimsprocessor.controller.GlobalExceptionHandler;
import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.CsvFileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class GlobalExceptionHandlingTest {

    private MockMvc mockMvc;
    private ClaimsProcessingService processingService;
    private CsvFileService csvFileService;

    @BeforeEach
    void setUp() {
        processingService = mock(ClaimsProcessingService.class);
        csvFileService = mock(CsvFileService.class);
        ClaimsController controller = new ClaimsController(
                processingService,
                csvFileService,
                mock(PlanRepository.class),
                mock(PlanCoverageRepository.class),
                mock(PolicyHolderRepository.class));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void validationFailureReturnsProblemDetail() throws Exception {
        mockMvc.perform(post("/api/claims/process")
                        .contentType("application/json")
                        .content("""
                                {
                                  "policyId":"",
                                  "policyHolderId":"",
                                  "dateOfService":"",
                                  "coverageMainCategory":"",
                                  "coverageSubCategory":"",
                                  "billedAmount":0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:abc-health:problem:validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("VAL_400"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void malformedJsonReturnsProblemDetail() throws Exception {
        mockMvc.perform(post("/api/claims/process")
                        .contentType("application/json")
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:abc-health:problem:malformed-payload"))
                .andExpect(jsonPath("$.errorCode").value("PAYLOAD_400"));
    }

    @Test
    void missingBatchPathFieldsReturnBadRequestProblem() throws Exception {
        mockMvc.perform(post("/api/claims/batch/paths")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:abc-health:problem:invalid-input"))
                .andExpect(jsonPath("$.errorCode").value("INPUT_400"));
    }

    @Test
    void missingBatchInputReturnsNotFoundProblem() throws Exception {
        mockMvc.perform(post("/api/claims/batch/paths")
                        .contentType("application/json")
                        .content("""
                                {
                                  "inputPath":"C:\\\\definitely\\\\missing-claims.csv",
                                  "outputPath":"C:\\\\definitely\\\\processed.csv"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:abc-health:problem:file-not-found"))
                .andExpect(jsonPath("$.errorCode").value("FILE_404"));
    }

    @Test
    void validRealtimeClaimRemainsSuccessful() throws Exception {
        when(processingService.processSingleRealtime(any(ClaimRequest.class)))
                .thenReturn(ClaimResult.builder()
                        .policyHolderPays(BigDecimal.ZERO)
                        .planPays(new BigDecimal("100.00"))
                        .build());

        mockMvc.perform(post("/api/claims/process")
                        .contentType("application/json")
                        .content("""
                                {
                                  "policyId":"100001",
                                  "policyHolderId":"1000011",
                                  "dateOfService":"2016-05-08",
                                  "coverageMainCategory":"Inpatient Hospital Care",
                                  "coverageSubCategory":"ROOM AND BOARD",
                                  "billedAmount":100
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planPays").value(100.00));
    }

    @Test
    void batchUploadPreservesE0001RowResult() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "claims.csv",
                "text/csv",
                "PolicyId,Policy holder Id,Date of service,Coverage Main Category,Coverage Sub Category,Billed Amount\n".getBytes());

        ClaimResult rowError = ClaimResult.error(
                new ClaimRequest(),
                "E0001",
                "Policy holder does not exist");
        when(csvFileService.readRequestsFromStream(any())).thenReturn(List.of(new ClaimRequest()));
        when(processingService.processBatch(any())).thenReturn(List.of(rowError));
        when(csvFileService.resultsToCsvString(any())).thenReturn("csv");

        mockMvc.perform(multipart("/api/claims/batch/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].errorCode").value("E0001"))
                .andExpect(jsonPath("$.results[0].errorMessage").value("Policy holder does not exist"));
    }

    @Test
    void fallbackExceptionDoesNotExposeInternalMessage() throws Exception {
        when(processingService.processSingleRealtime(any(ClaimRequest.class)))
                .thenThrow(new RuntimeException("secret implementation detail"));

        mockMvc.perform(post("/api/claims/process")
                        .contentType("application/json")
                        .content("""
                                {
                                  "policyId":"100001",
                                  "policyHolderId":"1000011",
                                  "dateOfService":"2016-05-08",
                                  "coverageMainCategory":"Inpatient Hospital Care",
                                  "coverageSubCategory":"ROOM AND BOARD",
                                  "billedAmount":100
                                }
                                """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value("urn:abc-health:problem:internal-error"))
                .andExpect(jsonPath("$.errorCode").value("INT_500"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
    }
}
