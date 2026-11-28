package com.abchealth.claimsprocessor.controller;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.CsvFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Claims Adjudication", description = "Endpoints for real-time claim calculation, batch CSV processing, and plan reference lookup")
public class ClaimsController {

    private final ClaimsProcessingService processingService;
    private final CsvFileService csvFileService;
    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;

    public ClaimsController(ClaimsProcessingService processingService,
                            CsvFileService csvFileService,
                            PlanRepository planRepository,
                            PlanCoverageRepository coverageRepository,
                            PolicyHolderRepository policyHolderRepository) {
        this.processingService = processingService;
        this.csvFileService = csvFileService;
        this.planRepository = planRepository;
        this.coverageRepository = coverageRepository;
        this.policyHolderRepository = policyHolderRepository;
    }

    @Operation(summary = "Adjudicate a single claim in real time",
            description = "Calculates Policy Holder Pays vs. Plan Pays and updated deductibles for a single claim JSON request.")
    @PostMapping("/claims/process")
    public ResponseEntity<ClaimResult> processSingleClaim(@RequestBody ClaimRequest request) {
        return ResponseEntity.ok(processingService.processSingleRealtime(request));
    }

    @Operation(summary = "Process batch CSV via local disk file paths",
            description = "Reads transactions sequentially from inputPath, applies deductible rules, and writes the 14-column CSV to outputPath.")
    @PostMapping("/claims/batch/paths")
    public ResponseEntity<?> processBatchByPaths(@RequestBody Map<String, String> payload) {
        try {
            String inputStr = payload.getOrDefault("inputPath", "").trim();
            String outputStr = payload.getOrDefault("outputPath", "").trim();
            if (inputStr.isEmpty() || outputStr.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Both inputPath and outputPath are required."));
            }
            Path inputPath = Path.of(inputStr);
            if (!Files.exists(inputPath)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Input file does not exist: " + inputPath));
            }
            Path outputPath = Path.of(outputStr);

            List<ClaimRequest> requests = csvFileService.readRequestsFromCsv(inputPath);
            List<ClaimResult> results = processingService.processBatch(requests);
            csvFileService.writeResultsToCsv(outputPath, results);

            return ResponseEntity.ok(Map.of(
                    "outputFile", outputPath.toAbsolutePath().toString(),
                    "results", results
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @Operation(summary = "Upload and adjudicate a batch CSV file",
            description = "Accepts a multipart .csv file upload and returns both structured JSON results and downloadable CSV text.")
    @PostMapping(value = "/claims/batch/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> processBatchUpload(@RequestParam("file") MultipartFile file) {
        try {
            List<ClaimRequest> requests = csvFileService.readRequestsFromStream(file.getInputStream());
            List<ClaimResult> results = processingService.processBatch(requests);
            String csvContent = csvFileService.resultsToCsvString(results);

            return ResponseEntity.ok(Map.of(
                    "results", results,
                    "csvContent", csvContent
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @Operation(summary = "Download SampleTransactions.csv",
            description = "Exports the 19 sample input transactions from the reference Excel workbook as a downloadable CSV.")
    @GetMapping("/claims/sample-input")
    public ResponseEntity<String> downloadSampleInputCsv() throws Exception {
        String csv = csvFileService.generateSampleTransactionsCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=SampleTransactions.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @Operation(summary = "Get loaded plans, coverage rules, and policyholders",
            description = "Returns all 3 insurance plans, 54 coverage rules, and 10 policyholder profiles loaded into H2.")
    @GetMapping("/reference")
    public ResponseEntity<?> getReferenceData() {
        return ResponseEntity.ok(Map.of(
                "plans", planRepository.findAll(),
                "coverages", coverageRepository.findAll(),
                "policyHolders", policyHolderRepository.findAll()
        ));
    }
}