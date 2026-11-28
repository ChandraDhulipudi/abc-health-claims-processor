package com.abchealth.claimsprocessor.controller;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.CsvFileService;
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

    /**
     * Interface 3: Real-Time REST API for single claim calculation.
     */
    @PostMapping("/claims/process")
    public ResponseEntity<ClaimResult> processSingleClaim(@RequestBody ClaimRequest request) {
        return ResponseEntity.ok(processingService.processSingleRealtime(request));
    }

    /**
     * Interface 1a (Web GUI): Process CSV using local file paths and write output CSV.
     */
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

    /**
     * Interface 1b (Web GUI): Upload CSV directly from browser and return JSON + downloadable CSV.
     */
    @PostMapping("/claims/batch/upload")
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

    /**
     * Download SampleTransactions.csv extracted from the reference Excel file.
     */
    @GetMapping("/claims/sample-input")
    public ResponseEntity<String> downloadSampleInputCsv() throws Exception {
        String csv = csvFileService.generateSampleTransactionsCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=SampleTransactions.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    /**
     * Reference data endpoint to populate Web UI dropdowns & plan explorer.
     */
    @GetMapping("/reference")
    public ResponseEntity<?> getReferenceData() {
        return ResponseEntity.ok(Map.of(
                "plans", planRepository.findAll(),
                "coverages", coverageRepository.findAll(),
                "policyHolders", policyHolderRepository.findAll()
        ));
    }
}