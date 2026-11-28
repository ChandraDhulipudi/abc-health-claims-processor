# ABC Health Insurance — Claims Adjudication Engine

An enterprise medical claims adjudication and deductible tracking engine built with **Java 21+** and **Spring Boot 4.2.0**. The system ingests insurance plan definitions, coverage matrices, and policyholder profiles from reference Excel data into an in-memory relational database and exposes three execution channels: an **interactive web dashboard**, a **RESTful API with Swagger/OpenAPI 3**, and a **headless batch CLI runner**.

---

## Key Capabilities

* **Sequential Batch Adjudication:** Processes multi-row CSV claim files in strict chronological/row order, dynamically updating both **Individual** and **Family** accumulated deductibles across family members sharing a policy.
* **Isolated Snapshot Execution:** Each batch run operates on an in-memory snapshot (`AdjudicationContext`) with $O(1)$ indexed lookups—preventing $N+1$ database queries while keeping baseline database records clean across repeated runs.
* **Strategy-Driven Benefit Rules:** Decoupled rule evaluation supporting **No Charge**, **Flat Dollar**, and **Coinsurance After Deductible** coverage models.
* **Real-Time Stateless API:** Instant single-claim adjudication (`POST /api/claims/process`) supporting custom accumulated deductible overrides.
* **Three Operational Interfaces:**
  1. **Web Dashboard** (`http://localhost:8080`) with drag-and-drop CSV upload, local disk batch execution, real-time claim simulator, KPI cards, and Chart.js financial split visualization.
  2. **Interactive Swagger UI** (`http://localhost:8080/swagger-ui.html`) with live request/response schemas.
  3. **Headless CLI Mode** (`java -jar claims-processor.jar <input.csv> <output.csv>`) for automated batch pipelines.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Runtime & Framework** | Java 21+, Spring Boot 4.2.0 (Web MVC, Data JPA, Validation) |
| **Database** | H2 In-Memory Database (`jdbc:h2:mem:abchealth`) |
| **Excel & CSV Processing** | Apache POI (`XSSFWorkbook`), `java.nio.file` streaming |
| **API Documentation** | Springdoc OpenAPI 3 (`springdoc-openapi-starter-webmvc-ui` 3.0.0) |
| **Frontend** | Semantic HTML5, Tailwind CSS, Vanilla ES Modules, Chart.js |
| **Build & Testing** | Maven Wrapper (`./mvnw`), JUnit 5, Lombok |

---

## Project Structure

```text
src/main/java/com/abchealth/claimsprocessor/
├── ClaimsProcessorApplication.java          # Spring Boot entry point
├── cli/
│   └── BatchCliRunner.java                  # CommandLineRunner for headless CLI batch execution
├── config/
│   └── OpenApiConfig.java                   # Swagger / OpenAPI 3 metadata configuration
├── controller/
│   ├── ClaimsController.java                # REST endpoints for claims, batch CSV, and reference data
│   └── GlobalExceptionHandler.java          # Centralized RFC 9457 ProblemDetail error responses
├── dto/
│   ├── ClaimRequest.java                    # Inbound claim payload (CSV row or JSON request)
│   └── ClaimResult.java                     # Outbound 14-field adjudicated claim result
├── loader/
│   └── ExcelDataLoader.java                 # Transactional startup loader for SamplePlanAndTransactionData.xlsx
├── model/
│   ├── Plan.java                            # Insurance plan entity (P001, P002, P003)
│   ├── PlanCoverage.java                    # Category/sub-category benefit rule mapping
│   └── PolicyHolder.java                    # Member enrollment, coverage dates, and deductible accumulators
├── repository/
│   ├── PlanRepository.java
│   ├── PlanCoverageRepository.java
│   └── PolicyHolderRepository.java
└── service/
    ├── ClaimsAdjudicationEngine.java        # Core adjudication service contract
    ├── ClaimsProcessingService.java         # Validation, snapshot orchestration, and adjudication flow
    ├── AdjudicationContext.java             # Pre-fetched O(1) lookup maps and mutable deductible state
    ├── CsvFileService.java                  # CSV reader/writer and sample export generator
    └── strategy/
        ├── BenefitCalculationStrategy.java  # Benefit rule calculation contract
        ├── BenefitCalculationOutcome.java   # Immutable payout and accumulator result record
        ├── BenefitStrategyResolver.java     # Spring-managed strategy registry
        ├── NoChargeStrategy.java            # 100% plan-paid preventive coverage
        ├── FlatDollarStrategy.java          # Fixed dollar benefit cap coverage
        └── PercentageAfterDeductibleStrategy.java # Coinsurance split gated by Ind/Fam deductibles

src/main/resources/
├── SamplePlanAndTransactionData.xlsx        # Reference plans, coverage rules, members, and 19 sample rows
├── application.properties                   # Server, H2, and JPA configuration
└── static/
    ├── index.html                           # Single-page operations console
    ├── css/styles.css                       # Custom table scrollbars and drag-and-drop styles
    └── js/app.js                            # XSS-safe modular frontend controller
```

---

## Adjudication Business Rules

On startup, `ExcelDataLoader` atomically loads **3 insurance plans**, **54 coverage rules**, and **10 policyholders** from `SamplePlanAndTransactionData.xlsx`.

### 1. Benefit Calculation Rules

| Coverage Rule | Financial Split Calculation | Deductible Accumulator Update | Specification `Processing Message` |
| :--- | :--- | :--- | :--- |
| **`No Charge`** | **Plan Pays:** `100%` of Billed<br>**Holder Pays:** `$0.00` | Unchanged | `Preventive Care - No Charge to policyholder` |
| **`$N FLAT`** | **Plan Pays:** `min(Billed, $N)`<br>**Holder Pays:** `Billed - Plan Pays` | `Ind += Holder Pays`<br>`Fam += Holder Pays` | `Flat dollar coverage - plan pays $<PlanPays> regardless of deductible` |
| **`X% AFTER DEDUCTIBLE`**<br>*(Deductible Not Met)* | **Plan Pays:** `$0.00` (`0%`)<br>**Holder Pays:** `100%` of Billed | `Ind += Holder Pays`<br>`Fam += Holder Pays` | `ANNUAL DEDUCTIBLE (INDIVIDUAL or FAMILY) not met, plan pays 0%` |
| **`X% AFTER DEDUCTIBLE`**<br>*(Individual or Family Met)* | **Plan Pays:** `X%` of Billed<br>**Holder Pays:** `Billed - Plan Pays` | `Ind += Holder Pays`<br>`Fam += Holder Pays` | `ANNUAL DEDUCTIBLE (INDIVIDUAL) met, plan pays <X>%` *(or `FAMILY`)* |

> **Family Deductible Sharing:** When any member under a `policyId` pays toward their deductible, both their `individualAccumulatedDeductible` and the shared `familyAccumulatedDeductible` across all members on that `policyId` increase by `policyHolderPays`. Once either threshold reaches the plan's annual limit, coinsurance applies immediately.

### 2. Validation & Rejection Error Codes

Invalid transactions are preserved in-place in batch outputs with zeroed financial payouts and standardized error codes:

| Error Code | Error Message | Trigger Condition |
| :--- | :--- | :--- |
| **`E0001`** | `Policy holder does not exist` | Missing `policyHolderId`, unknown member, or mismatched `policyId` |
| **`E0002`** | `Policy holder not covered on date of service` | `dateOfService` is before `coverageStartDate` or after `coverageEndDate` |
| **`E0003`** | `Service not covered under policy plan` | `coverageMainCategory` + `coverageSubCategory` is not covered under the member's `planId` |
| **`E0004`** | `Invalid transaction data` | Missing/malformed date (`YYYY-MM-DD`) or missing/negative `billedAmount` |

---

## Getting Started

### Prerequisites
* **Java 21** or higher
* Maven (or use the included `./mvnw` / `mvnw.cmd` wrapper)

### 1. Run the Verification Test Suite
Validates the adjudication engine row-by-row against all 19 benchmark transactions in `SampleTransactionsProcessed`:
```bash
./mvnw test
```

### 2. Start the Web Application & API Server
```bash
./mvnw spring-boot:run
```

Once running, access:
* **Web Dashboard:** [http://localhost:8080](http://localhost:8080)
* **Swagger UI (OpenAPI 3):** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
* **OpenAPI JSON Spec:** [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)
* **H2 Database Console:** [http://localhost:8080/h2-console](http://localhost:8080/h2-console) *(JDBC URL: `jdbc:h2:mem:abchealth`, User: `sa`, Password: empty)*

---

## REST API Reference

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/claims/process` | Adjudicate a single claim JSON payload in real time |
| `POST` | `/api/claims/batch/paths` | Adjudicate a local CSV file via `{ "inputPath": "...", "outputPath": "..." }` |
| `POST` | `/api/claims/batch/upload` | Upload a multipart `.csv` file (`file` field) and receive JSON + CSV output |
| `GET` | `/api/claims/sample-input` | Download the 19-row `SampleTransactions.csv` benchmark input file |
| `GET` | `/api/reference` | Retrieve all loaded plans, coverage rules, and policy holders |

### Example: Real-Time Claim Adjudication (`POST /api/claims/process`)

**`curl`:**
```bash
curl -X POST http://localhost:8080/api/claims/process \
  -H "Content-Type: application/json" \
  -d '{
    "policyId": "100001",
    "policyHolderId": "1000011",
    "dateOfService": "2016-05-08",
    "coverageMainCategory": "Inpatient Hospital Care",
    "coverageSubCategory": "ROOM AND BOARD",
    "billedAmount": 1000.00,
    "individualAccumulatedDeductible": 6000.00,
    "familyAccumulatedDeductible": 6000.00
  }'
```

**PowerShell:**
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/claims/process" `
  -Method Post `
  -ContentType "application/json" `
  -Body '{
    "policyId": "100001",
    "policyHolderId": "1000011",
    "dateOfService": "2016-05-08",
    "coverageMainCategory": "Inpatient Hospital Care",
    "coverageSubCategory": "ROOM AND BOARD",
    "billedAmount": 1000.00,
    "individualAccumulatedDeductible": 6000.00,
    "familyAccumulatedDeductible": 6000.00
  }'
```

---

## Headless Batch CLI Usage

Package the executable JAR and pass `<inputCsvPath>` and `<outputCsvPath>` as positional arguments. When two file arguments are detected, `BatchCliRunner` executes the batch pipeline without starting an interactive session and exits with status code `0` (success) or `1` (error):

```bash
./mvnw clean package -DskipTests
java -jar target/claims-processor-0.0.1-SNAPSHOT.jar SampleTransactions.csv SampleTransactionsProcessed.csv
```

### CSV File Schemas

* **Input CSV (6 Columns):**
  `PolicyId, PolicyHolderId, DateOfService, CoverageMainCategory, CoverageSubCategory, BilledAmount`
* **Output CSV (14 Columns):**
  `PolicyId, PolicyHolderId, DateOfService, CoverageMainCategory, CoverageSubCategory, BilledAmount, PolicyHolderPays, PlanPays, RuleUsed, IndividualAccumulatedDeductible, FamilyAccumulatedDeductible, ErrorCode, ErrorMessage, ProcessingMessage`