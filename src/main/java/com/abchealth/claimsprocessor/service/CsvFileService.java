package com.abchealth.claimsprocessor.service;

import com.abchealth.claimsprocessor.dto.ClaimRequest;
import com.abchealth.claimsprocessor.dto.ClaimResult;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class CsvFileService {

    private static final String[] OUTPUT_HEADERS = {
            "PolicyId",
            "Policy holder Id",
            "Date of service",
            "Coverage Main Category",
            "Coverage Sub Category",
            "Billed Amount",
            "Policy Holder pays",
            "Plan Pays",
            "Rule used",
            "Individual accumulated deductible as of service date",
            "Family accumulated deductible as of service date",
            "Error Code",
            "Error Message",
            "Processing message"
    };

    public List<ClaimRequest> readRequestsFromCsv(Path inputPath) throws IOException {
        try (Reader reader = Files.newBufferedReader(inputPath, StandardCharsets.UTF_8)) {
            return parseCsvReader(reader);
        }
    }

    public List<ClaimRequest> readRequestsFromStream(InputStream inputStream) throws IOException {
        try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            return parseCsvReader(reader);
        }
    }

    private List<ClaimRequest> parseCsvReader(Reader reader) throws IOException {
        List<ClaimRequest> requests = new ArrayList<>();
        try (CSVReader csvReader = new CSVReader(reader)) {
            List<String[]> rows;
            try {
                rows = csvReader.readAll();
            } catch (CsvException ex) {
                throw new IOException("Malformed CSV data.", ex);
            }
            for (int i = 1; i < rows.size(); i++) { // skip header row
                String[] row = rows.get(i);
                if (row.length == 0 || (row.length == 1 && row[0].trim().isEmpty())) {
                    continue;
                }
                ClaimRequest req = new ClaimRequest();
                req.setPolicyId(col(row, 0));
                req.setPolicyHolderId(col(row, 1));
                req.setDateOfService(col(row, 2));
                req.setCoverageMainCategory(col(row, 3));
                req.setCoverageSubCategory(col(row, 4));
                String billedStr = col(row, 5);
                if (!billedStr.isEmpty()) {
                    try {
                        req.setBilledAmount(new BigDecimal(billedStr));
                    } catch (NumberFormatException ignored) {
                        req.setBilledAmount(null);
                    }
                }
                requests.add(req);
            }
        }
        return requests;
    }

    public void writeResultsToCsv(Path outputPath, List<ClaimResult> results) throws IOException {
        if (outputPath.getParent() != null) {
            Files.createDirectories(outputPath.getParent());
        }
        try (Writer writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
            writeCsv(writer, results);
        }
    }

    public String resultsToCsvString(List<ClaimResult> results) throws IOException {
        StringWriter sw = new StringWriter();
        writeCsv(sw, results);
        return sw.toString();
    }

    private void writeCsv(Writer writer, List<ClaimResult> results) throws IOException {
        try (CSVWriter csvWriter = new CSVWriter(writer)) {
            csvWriter.writeNext(OUTPUT_HEADERS, false);
            for (ClaimResult r : results) {
                csvWriter.writeNext(new String[]{
                        nvl(r.getPolicyId()),
                        nvl(r.getPolicyHolderId()),
                        nvl(r.getDateOfService()),
                        nvl(r.getCoverageMainCategory()),
                        nvl(r.getCoverageSubCategory()),
                        fmtDecimal(r.getBilledAmount()),
                        fmtDecimal(r.getPolicyHolderPays()),
                        fmtDecimal(r.getPlanPays()),
                        nvl(r.getRuleUsed()),
                        fmtDecimal(r.getIndividualAccumulatedDeductible()),
                        fmtDecimal(r.getFamilyAccumulatedDeductible()),
                        nvl(r.getErrorCode()),
                        nvl(r.getErrorMessage()),
                        nvl(r.getProcessingMessage())
                }, false);
            }
        }
    }

    /**
     * Generates a CSV copy of the SampleTransactions tab from the bundled Excel file
     * so users can test batch mode with one click.
     */
    public String generateSampleTransactionsCsv() throws Exception {
        StringWriter sw = new StringWriter();
        try (InputStream is = new ClassPathResource("SamplePlanAndTransactionData.xlsx").getInputStream();
             Workbook wb = new XSSFWorkbook(is);
             CSVWriter csvWriter = new CSVWriter(sw)) {

            Sheet sheet = wb.getSheet("SampleTransactions");
            for (int i = 0; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String[] line = new String[6];
                for (int c = 0; c < 6; c++) {
                    Cell cell = row.getCell(c);
                    if (cell == null) {
                        line[c] = "";
                    } else if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                        line[c] = cell.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString();
                    } else if (cell.getCellType() == CellType.NUMERIC) {
                        line[c] = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
                    } else {
                        line[c] = cell.toString().trim();
                    }
                }
                if (!line[0].isEmpty()) {
                    csvWriter.writeNext(line, false);
                }
            }
        }
        return sw.toString();
    }

    private String col(String[] row, int idx) {
        return idx < row.length && row[idx] != null ? row[idx].trim() : "";
    }

    private String nvl(String val) {
        return val == null ? "" : val;
    }

    private String fmtDecimal(BigDecimal val) {
        return val == null ? "" : val.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}