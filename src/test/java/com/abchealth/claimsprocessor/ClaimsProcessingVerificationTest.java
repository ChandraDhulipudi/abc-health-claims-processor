package com.abchealth.claimsprocessor;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.abchealth.claimsprocessor.service.ClaimsProcessingService;
import com.abchealth.claimsprocessor.service.CsvFileService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class ClaimsProcessingVerificationTest {

    @Autowired
    private CsvFileService csvFileService;

    @Autowired
    private ClaimsProcessingService processingService;

    @Test
    void verifyAll19SampleTransactionsMatchProcessedSheetExactly() throws Exception {
        String sampleCsv = csvFileService.generateSampleTransactionsCsv();
        List<ClaimRequest> requests = csvFileService.readRequestsFromStream(
                new ByteArrayInputStream(sampleCsv.getBytes(StandardCharsets.UTF_8))
        );

        List<ClaimResult> actualResults = processingService.processBatch(requests);

        try (InputStream is = new ClassPathResource("SamplePlanAndTransactionData.xlsx").getInputStream();
             Workbook wb = new XSSFWorkbook(is)) {

            Sheet expectedSheet = wb.getSheet("SampleTransactionsProcessed");
            assertEquals(19, actualResults.size(), "Expected 19 processed claims");

            for (int i = 0; i < actualResults.size(); i++) {
                Row row = expectedSheet.getRow(i + 1);
                ClaimResult actual = actualResults.get(i);

                String expectedErrorCode = cellStr(row.getCell(11));
                if (!expectedErrorCode.isEmpty()) {
                    assertEquals(expectedErrorCode, actual.getErrorCode(), "Row " + (i + 1) + " error code");
                    assertEquals(cellStr(row.getCell(12)), actual.getErrorMessage(), "Row " + (i + 1) + " error msg");
                } else {
                    assertEquals(cellDec(row.getCell(6)), actual.getPolicyHolderPays(), "Row " + (i + 1) + " Policy Holder pays");
                    assertEquals(cellDec(row.getCell(7)), actual.getPlanPays(), "Row " + (i + 1) + " Plan Pays");
                    assertEquals(cellStr(row.getCell(8)), actual.getRuleUsed(), "Row " + (i + 1) + " Rule used");
                    assertEquals(cellDec(row.getCell(9)), actual.getIndividualAccumulatedDeductible(), "Row " + (i + 1) + " Ind Ded");
                    assertEquals(cellDec(row.getCell(10)), actual.getFamilyAccumulatedDeductible(), "Row " + (i + 1) + " Fam Ded");
                    assertEquals(cellStr(row.getCell(13)), actual.getProcessingMessage(), "Row " + (i + 1) + " Processing msg");
                }
            }
        }
    }

    private String cellStr(Cell c) {
        if (c == null || c.getCellType() == CellType.BLANK) return "";
        return c.toString().trim();
    }

    private BigDecimal cellDec(Cell c) {
        return BigDecimal.valueOf(c.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP);
    }
}