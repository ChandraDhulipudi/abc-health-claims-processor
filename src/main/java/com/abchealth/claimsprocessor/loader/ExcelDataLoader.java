package com.abchealth.claimsprocessor.loader;

import com.abchealth.claimsprocessor.model.Plan;
import com.abchealth.claimsprocessor.model.PlanCoverage;
import com.abchealth.claimsprocessor.model.PolicyHolder;
import com.abchealth.claimsprocessor.repository.PlanCoverageRepository;
import com.abchealth.claimsprocessor.repository.PlanRepository;
import com.abchealth.claimsprocessor.repository.PolicyHolderRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExcelDataLoader {

    private final PlanRepository planRepository;
    private final PlanCoverageRepository coverageRepository;
    private final PolicyHolderRepository policyHolderRepository;

    @PostConstruct
    @Transactional
    public void loadReferenceData() {
        if (planRepository.count() > 0) {
            return;
        }

        try (InputStream is = new ClassPathResource("SamplePlanAndTransactionData.xlsx").getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            List<Plan> plans = parsePlans(workbook.getSheet("PlanDescriptions"));
            List<PlanCoverage> coverages = parsePlanCoverages(workbook.getSheet("PlanCoverage"));
            List<PolicyHolder> holders = parsePolicies(workbook.getSheet("PolicyData"));

            planRepository.saveAll(plans);
            coverageRepository.saveAll(coverages);
            policyHolderRepository.saveAll(holders);

            log.info("Loaded {} plans, {} coverage rules, and {} policy holders in a single transaction.",
                    plans.size(), coverages.size(), holders.size());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load reference data from SamplePlanAndTransactionData.xlsx", e);
        }
    }

    private List<Plan> parsePlans(Sheet sheet) {
        List<Plan> plans = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;
            String planId = getString(row.getCell(0));
            if (planId.isEmpty() || "PlanId".equalsIgnoreCase(planId)) continue;

            plans.add(new Plan(
                    planId,
                    getString(row.getCell(1)).replaceAll("\\s+", " "),
                    getString(row.getCell(2)),
                    getDecimal(row.getCell(3)),
                    getDecimal(row.getCell(4)),
                    getDecimal(row.getCell(5))
            ));
        }
        return plans;
    }

    private List<PlanCoverage> parsePlanCoverages(Sheet sheet) {
        List<PlanCoverage> coverages = new ArrayList<>();
        String currentMainCategory = "";

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String mainCat = getString(row.getCell(0));
            String subCat = getString(row.getCell(1));

            if ("Main Category".equalsIgnoreCase(mainCat)) continue;
            if (mainCat.toLowerCase().startsWith("how to read")) break;

            if (!mainCat.isEmpty() && subCat.isEmpty()) {
                currentMainCategory = mainCat.trim();
                continue;
            }
            if (!subCat.isEmpty() && !currentMainCategory.isEmpty()) {
                String cleanSub = subCat.trim();
                coverages.add(new PlanCoverage("P001", currentMainCategory, cleanSub, normalizeRule(getString(row.getCell(2)))));
                coverages.add(new PlanCoverage("P002", currentMainCategory, cleanSub, normalizeRule(getString(row.getCell(3)))));
                coverages.add(new PlanCoverage("P003", currentMainCategory, cleanSub, normalizeRule(getString(row.getCell(4)))));
            }
        }
        return coverages;
    }

    private List<PolicyHolder> parsePolicies(Sheet sheet) {
        List<PolicyHolder> holders = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String policyId = getString(row.getCell(0));
            if (policyId.isEmpty() || "PolicyId".equalsIgnoreCase(policyId)) continue;
            if (policyId.toLowerCase().startsWith("note")) break;

            holders.add(new PolicyHolder(
                    getString(row.getCell(1)),
                    policyId,
                    getString(row.getCell(2)),
                    getString(row.getCell(3)),
                    getString(row.getCell(4)),
                    getDate(row.getCell(5)),
                    getDate(row.getCell(6)),
                    getDecimal(row.getCell(7)),
                    getDecimal(row.getCell(8))
            ));
        }
        return holders;
    }

    private String normalizeRule(String raw) {
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d+(\\.\\d+)?$")) {
            return "$" + new BigDecimal(trimmed).stripTrailingZeros().toPlainString() + " FLAT";
        }
        return trimmed;
    }

    private String getString(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return "";
        if (cell.getCellType() == CellType.NUMERIC) {
            double val = cell.getNumericCellValue();
            if (val == Math.floor(val)) return String.valueOf((long) val);
            return String.valueOf(val);
        }
        return cell.toString().trim();
    }

    private BigDecimal getDecimal(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (cell.getCellType() == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP);
        }
        String cleaned = cell.toString().replace("$", "").replace(",", "").trim();
        return cleaned.isEmpty() ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
    }

    private LocalDate getDate(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return null;
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
        String text = cell.toString().trim();
        return text.isEmpty() ? null : LocalDate.parse(text);
    }
}