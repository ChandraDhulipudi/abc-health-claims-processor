package com.abchealth.claimsprocessor.cli;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.CsvFileService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Supports Batch CLI execution:
 * java -jar claims-processor.jar <inputTransactionFile.csv> <outputTransactionFile.csv>
 */
@Component
public class BatchCliRunner implements CommandLineRunner {

    private final CsvFileService csvFileService;
    private final ClaimsProcessingService processingService;
    private final ApplicationContext context;

    public BatchCliRunner(CsvFileService csvFileService,
                          ClaimsProcessingService processingService,
                          ApplicationContext context) {
        this.csvFileService = csvFileService;
        this.processingService = processingService;
        this.context = context;
    }

    @Override
    public void run(String... args) throws Exception {
        List<String> nonOptionArgs = Arrays.stream(args)
                .filter(a -> !a.startsWith("--"))
                .toList();

        if (nonOptionArgs.isEmpty()) {
            // Normal web server startup
            return;
        }

        if (nonOptionArgs.size() < 2) {
            System.err.println("Usage: claims-processor <inputTransactionFile.csv> <outputTransactionFile.csv>");
            System.exit(SpringApplication.exit(context, () -> 1));
            return;
        }

        Path inputPath = Path.of(nonOptionArgs.get(0));
        Path outputPath = Path.of(nonOptionArgs.get(1));

        if (!Files.exists(inputPath)) {
            System.err.println("Input file not found: " + inputPath.toAbsolutePath());
            System.exit(SpringApplication.exit(context, () -> 1));
            return;
        }

        List<ClaimRequest> requests = csvFileService.readRequestsFromCsv(inputPath);
        List<ClaimResult> results = processingService.processBatch(requests);
        csvFileService.writeResultsToCsv(outputPath, results);

        System.out.printf("Batch processing complete. Processed %d claims -> %s%n",
                results.size(), outputPath.toAbsolutePath());
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}