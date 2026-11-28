package com.abchealth.claimsprocessor.loader;

import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PlanCoverage;
import com.abchealth.claimsprocessor.model.PolicyHolder;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import jakarta.annotation.PostConstruct;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

@Component
public class ExcelDataLoader {

    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;

    public ExcelDataLoader(PlanRepository planRepository,
                           PlanCoverageRepository coverageRepository,
                           PolicyHolderRepository policyHolderRepository) {
        this.planRepository = planRepository;
        this.coverageRepository = coverageRepository;
        this.policyHolderRepository = policyHolderRepository;
    }

    @PostConstruct
    public void loadReferenceData() {
        if (planRepository.count() > 0) {
            return;
        }
        try (InputStream is = new ClassPathResource("SamplePlanAndTransactionData.xlsx").getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            loadPlans(workbook.getSheet("PlanDescriptions"));
            loadPlanCoverages(workbook.getSheet("PlanCoverage"));
            loadPolicies(workbook.getSheet("PolicyData"));

            System.out.printf("Loaded %d plans, %d coverage rules, and %d policy holders.%n",
                    planRepository.count(), coverageRepository.count(), policyHolderRepository.count());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load reference data from SamplePlanAndTransactionData.xlsx", e);
        }
    }

    private void loadPlans(Sheet sheet) {
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;
            String planId = getString(row.getCell(0));
            if (planId.isEmpty() || "PlanId".equalsIgnoreCase(planId)) continue;

            String planName = getString(row.getCell(1)).replaceAll("\\s+", " ");
            String coverageType = getString(row.getCell(2));
            BigDecimal premium = getDecimal(row.getCell(3));
            BigDecimal indDeductible = getDecimal(row.getCell(4));
            BigDecimal famDeductible = getDecimal(row.getCell(5));

            planRepository.save(new Plan(planId, planName, coverageType, premium, indDeductible, famDeductible));
        }
    }

    private void loadPlanCoverages(Sheet sheet) {
        String currentMainCategory = "";
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String mainCat = getString(row.getCell(0));
            String subCat = getString(row.getCell(1));

            if ("Main Category".equalsIgnoreCase(mainCat)) {
                continue;
            }
            if (mainCat.toLowerCase().startsWith("how to read")) {
                break;
            }
            if (!mainCat.isEmpty() && subCat.isEmpty()) {
                currentMainCategory = mainCat.trim();
                continue;
            }
            if (!subCat.isEmpty() && !currentMainCategory.isEmpty()) {
                String p001Rule = normalizeRule(getString(row.getCell(2)));
                String p002Rule = normalizeRule(getString(row.getCell(3)));
                String p003Rule = normalizeRule(getString(row.getCell(4)));

                coverageRepository.save(new PlanCoverage("P001", currentMainCategory, subCat.trim(), p001Rule));
                coverageRepository.save(new PlanCoverage("P002", currentMainCategory, subCat.trim(), p002Rule));
                coverageRepository.save(new PlanCoverage("P003", currentMainCategory, subCat.trim(), p003Rule));
            }
        }
    }

    private void loadPolicies(Sheet sheet) {
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String policyId = getString(row.getCell(0));
            if (policyId.isEmpty() || "PolicyId".equalsIgnoreCase(policyId)) {
                continue;
            }
            if (policyId.toLowerCase().startsWith("note")) {
                break;
            }

            String holderId = getString(row.getCell(1));
            String firstName = getString(row.getCell(2));
            String lastName = getString(row.getCell(3));
            String planId = getString(row.getCell(4));
            LocalDate startDate = getDate(row.getCell(5));
            LocalDate endDate = getDate(row.getCell(6));
            BigDecimal indAccum = getDecimal(row.getCell(7));
            BigDecimal famAccum = getDecimal(row.getCell(8));

            policyHolderRepository.save(new PolicyHolder(
                    holderId, policyId, firstName, lastName, planId, startDate, endDate, indAccum, famAccum
            ));
        }
    }

    private String normalizeRule(String raw) {
        String trimmed = raw.trim();
        if (trimmed.matches("\\d+(\\.\\d+)?")) {
            return "$" + new BigDecimal(trimmed).stripTrailingZeros().toPlainString() + " FLAT";
        }
        return trimmed;
    }

    private String getString(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN -> Boolean.toString(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private BigDecimal getDecimal(Cell cell) {
        if (cell == null) return BigDecimal.ZERO;
        if (cell.getCellType() == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue());
        }
        String val = getString(cell);
        return val.isEmpty() ? BigDecimal.ZERO : new BigDecimal(val);
    }

    private LocalDate getDate(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return null;
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            Date date = cell.getDateCellValue();
            return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
        String text = getString(cell);
        return text.isEmpty() ? null : LocalDate.parse(text.substring(0, 10));
    }
}