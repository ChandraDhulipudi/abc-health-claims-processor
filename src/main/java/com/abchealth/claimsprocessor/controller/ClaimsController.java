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
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.InvalidPathException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Claims Adjudication", description = "Endpoints for real-time claim calculation, batch CSV processing, and plan reference lookup")
public class ClaimsController {

    private final ClaimsProcessingService processingService;
    private final CsvFileService csvFileService;
    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;

    @Operation(summary = "Adjudicate a single claim in real time",
            description = "Calculates Policy Holder Pays vs. Plan Pays and updated deductibles for a single claim JSON request.")
    @PostMapping("/claims/process")
    public ResponseEntity<ClaimResult> processSingleClaim(@Valid @RequestBody ClaimRequest request) {
        return ResponseEntity.ok(processingService.processSingleRealtime(request));
    }

    @Operation(summary = "Process batch CSV via local disk file paths",
            description = "Reads transactions sequentially from inputPath, applies deductible rules, and writes the 14-column CSV to outputPath.")
    @PostMapping("/claims/batch/paths")
    public ResponseEntity<?> processBatchByPaths(@RequestBody Map<String, String> payload) throws IOException {
        if (payload == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both inputPath and outputPath are required.");
        }
        String inputStr = payload.getOrDefault("inputPath", "").trim();
        String outputStr = payload.getOrDefault("outputPath", "").trim();
        if (inputStr.isEmpty() || outputStr.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both inputPath and outputPath are required.");
        }

        Path inputPath;
        Path outputPath;
        try {
            inputPath = Path.of(inputStr);
            outputPath = Path.of(outputStr);
        } catch (InvalidPathException ex) {
            throw ex;
        }
        if (!Files.isRegularFile(inputPath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Input file does not exist.");
        }

        List<ClaimRequest> requests = csvFileService.readRequestsFromCsv(inputPath);
        List<ClaimResult> results = processingService.processBatch(requests);
        csvFileService.writeResultsToCsv(outputPath, results);

        return ResponseEntity.ok(Map.of(
                "outputFile", outputPath.toAbsolutePath().toString(),
                "results", results
        ));
    }

    @Operation(summary = "Upload and adjudicate a batch CSV file",
            description = "Accepts a multipart .csv file upload and returns both structured JSON results and downloadable CSV text.")
    @PostMapping(value = "/claims/batch/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> processBatchUpload(@RequestParam("file") MultipartFile file) throws IOException {
        List<ClaimRequest> requests = csvFileService.readRequestsFromStream(file.getInputStream());
        List<ClaimResult> results = processingService.processBatch(requests);
        String csvContent = csvFileService.resultsToCsvString(results);

        return ResponseEntity.ok(Map.of(
                "results", results,
                "csvContent", csvContent
        ));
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