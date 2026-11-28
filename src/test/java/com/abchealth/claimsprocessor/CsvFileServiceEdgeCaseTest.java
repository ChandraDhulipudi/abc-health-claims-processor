package com.abchealth.claimsprocessor;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.service.CsvFileService;
import com.opencsv.CSVReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CsvFileServiceEdgeCaseTest {

    private final CsvFileService csvFileService = new CsvFileService();

    @TempDir
    Path tempDir;

    @Test
    void blankRowIsSkippedAndShortRowIsParsedWithBlankFields() throws Exception {
        Path input = tempDir.resolve("transactions.csv");
        Files.writeString(input,
                "PolicyId,Policy holder Id,Date of service,Coverage Main Category,Coverage Sub Category,Billed Amount\n"
                        + "\n"
                        + "100001,1000011,2016-05-08,Outpatient Services\n",
                StandardCharsets.UTF_8);

        List<ClaimRequest> requests = csvFileService.readRequestsFromCsv(input);

        assertEquals(1, requests.size());
        assertEquals("100001", requests.get(0).getPolicyId());
        assertEquals("1000011", requests.get(0).getPolicyHolderId());
        assertEquals("", requests.get(0).getCoverageSubCategory());
        assertNull(requests.get(0).getBilledAmount());
    }

    @Test
    void malformedBilledAmountProducesNullRequestAmount() throws Exception {
        Path input = tempDir.resolve("malformed-billed.csv");
        Files.writeString(input,
                "PolicyId,Policy holder Id,Date of service,Coverage Main Category,Coverage Sub Category,Billed Amount\n"
                        + "100001,1000011,2016-05-08,Outpatient Services,PRIMARY CARE OFFICE VISIT,not-a-number\n",
                StandardCharsets.UTF_8);

        List<ClaimRequest> requests = csvFileService.readRequestsFromCsv(input);

        assertEquals(1, requests.size());
        assertNull(requests.get(0).getBilledAmount());
    }

    @Test
    void headerOnlyFileProducesNoRequests() throws Exception {
        Path input = tempDir.resolve("header-only.csv");
        Files.writeString(input,
                "PolicyId,Policy holder Id,Date of service,Coverage Main Category,Coverage Sub Category,Billed Amount\n",
                StandardCharsets.UTF_8);

        assertEquals(0, csvFileService.readRequestsFromCsv(input).size());
    }

    @Test
    void outputContainsExactlyFourteenColumnsAndPreservesErrorRow() throws Exception {
        ClaimResult error = ClaimResult.error(
                ClaimRequest.builder()
                        .policyId("100001")
                        .policyHolderId("1000016")
                        .dateOfService("2016-07-31")
                        .coverageMainCategory("Prescription Drugs")
                        .coverageSubCategory("GENERIC")
                        .billedAmount(new BigDecimal("61.40"))
                        .build(),
                "E0001",
                "Policy holder does not exist");

        String csv = csvFileService.resultsToCsvString(List.of(error));
        try (CSVReader reader = new CSVReader(new StringReader(csv))) {
            List<String[]> rows = reader.readAll();
            assertEquals(2, rows.size());
            assertEquals(14, rows.get(0).length);
            assertEquals(14, rows.get(1).length);
            assertEquals("1000016", rows.get(1)[1]);
            assertEquals("E0001", rows.get(1)[11]);
            assertEquals("Policy holder does not exist", rows.get(1)[12]);
        }
    }

    @Test
    void writesAndReadsPortableTemporaryCsvFile() throws Exception {
        ClaimResult success = ClaimResult.builder()
                .policyId("100001")
                .policyHolderId("1000011")
                .dateOfService("2016-05-08")
                .coverageMainCategory("Inpatient Hospital Care")
                .coverageSubCategory("ROOM AND BOARD")
                .billedAmount(new BigDecimal("100"))
                .policyHolderPays(new BigDecimal("100"))
                .planPays(BigDecimal.ZERO)
                .ruleUsed("40% AFTER DEDUCTIBLE")
                .individualAccumulatedDeductible(new BigDecimal("100"))
                .familyAccumulatedDeductible(new BigDecimal("100"))
                .processingMessage("ANNUAL DEDUCTIBLE (INDIVIDUAL or FAMILY) not met")
                .build();

        Path output = tempDir.resolve("processed.csv");
        csvFileService.writeResultsToCsv(output, List.of(success));

        try (CSVReader reader = new CSVReader(
                Files.newBufferedReader(output, StandardCharsets.UTF_8))) {
            List<String[]> rows = reader.readAll();
            assertEquals(2, rows.size());
            assertEquals("100.00", rows.get(1)[6]);
            assertEquals("0.00", rows.get(1)[7]);
            assertEquals("40% AFTER DEDUCTIBLE", rows.get(1)[8]);
        }
    }
}
