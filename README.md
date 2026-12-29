# Trade Reconcile V2 — FX Post-Trade Operations

An AI-assisted educational full-stack project simulating FX trade reconciliation and exception management.

## Executive Summary

Trade Reconcile compares internal trade records with external confirmation ledgers, identifies discrepancies, and supports exception investigation through a persistent case management workflow.

The project demonstrates banking technology concepts including data validation, transaction matching, operational risk controls, database transactions, audit logging, REST APIs and automated testing.

## Features

- CSV ingestion and schema validation
- Exact decimal comparison using Java BigDecimal
- Trade matching by unique trade ID
- Missing trade, field mismatch and duplicate detection
- Reconciliation dashboard and exception CSV export
- Persistent reconciliation batch history
- Exception resolution with mandatory review notes
- Transactional case updates and audit logging
- Separate HTML, CSS and JavaScript frontend
- Automated Java and legacy Python testing

## Architecture

```mermaid
flowchart TD
    A[Internal CSV Ledger] --> C[Web Dashboard]
    B[External CSV Ledger] --> C
    C --> D[Spring Boot REST Controller]
    D --> E[CSV Ledger Parser]
    E --> F[Reconciliation Service]
    F --> G[Batch and Exception Service]
    G --> H[(H2 Database)]
    G --> I[Case Resolution and Audit Log]
    G --> C
    C --> J[Exception CSV Report]
```

## Technology Stack

| Layer | Technology |
|---|---|
| Frontend | HTML, CSS, JavaScript |
| Backend | Java 21, Spring Boot |
| CSV Processing | Apache Commons CSV |
| Persistence | Spring JDBC, H2 |
| Testing | JUnit, Spring Boot Test |
| Build | Maven |
| CI | GitHub Actions |
| Legacy V1 | Python, FastAPI |

## Run V2

Requires JDK 21 or later and Maven.

```bash
mvn -f java-backend/pom.xml spring-boot:run
```

Open http://localhost:8080 or the forwarded port 8080 in GitHub Codespaces.

1. Click **Load sample data**.
2. Click **Run reconciliation**.
3. Review the exceptions and their details.
4. Resolve an exception with a review note.
5. View the audit log.
6. Reload a previous batch or export the exception CSV.

## Expected Sample Results

| Metric | Value |
|---|---:|
| Internal ledger rows | 7 |
| External ledger rows | 6 |
| Unique trade IDs | 7 |
| Matched trades | 3 |
| Exceptions | 4 |
| Match rate | 42.9% |

The four exceptions comprise one mismatch, one missing internal trade, one missing external trade and one duplicate ID.

Resolving a case records its review outcome without changing the original matching classification.

## REST API

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/sample | Load synthetic ledgers |
| POST | /api/reconcile | Reconcile and save a batch |
| GET | /api/batches | List recent batches |
| GET | /api/batches/{id} | Retrieve saved results |
| POST | /api/batches/{id}/cases/{trade}/resolve | Resolve an open case |
| GET | /api/batches/{id}/audit | Retrieve review events |

## Testing

```bash
mvn -f java-backend/pom.xml clean test
python -m unittest -v test_app
```

Java tests cover sample results, database-backed exception resolution, repeated resolution prevention, validation and decimal normalization.

The original Python implementation and tests are retained. See [V1 documentation](README-PROJECT.md).

## Limitations

Educational simulation only. Use synthetic data exclusively. No bank affiliation, real settlement, authentication, user-level authorization or actual ledger write-back.

Raw CSV files are not retained, but reconciliation results and case notes are stored in a local H2 database. The audit log is a functional demonstration, not a tamper-proof production audit system.

Matching is deterministic and uses exact field comparisons rather than fuzzy matching or tolerance-based rules.
