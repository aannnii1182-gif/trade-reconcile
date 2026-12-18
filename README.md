# Trade Reconcile

![CI](../../actions/workflows/ci.yml/badge.svg)

An automated FX trade reconciliation platform designed
to demonstrate post-trade banking operations,
transaction matching and exception management.

## Business Objective

Compare internal trade records against external
confirmation records, identify discrepancies and
support operational risk management through
automated reconciliation and exception reporting.

## Key Features

- CSV transaction data import and validation
- Automated transaction matching by unique trade ID
- Field-level comparison of currency pair, trade
  direction, amount, exchange rate and settlement date
- Detection of four categories of trade exceptions
- Interactive reconciliation dashboard
- Transaction search and status filtering
- Exception report export in CSV format
- Automated testing through GitHub Actions

## Technology Stack

| Component | Technology |
|---|---|
| Frontend | HTML, CSS, JavaScript |
| Backend | Python, FastAPI |
| Data Processing | Python CSV, Decimal |
| Matching Engine | Rule-based reconciliation |
| Version Control | Git, GitHub |
| Testing | Python unittest |
| Continuous Integration | GitHub Actions |
| Development Environment | GitHub Codespaces |

## System Architecture

```text
Internal Ledger + External Ledger
                |
          CSV Validation
                |
     Reconciliation Engine
                |
        Exception Detection
                |
      Dashboard & CSV Report
```

## Exception Categories

| Status | Description |
|---|---|
| MATCHED | All required transaction fields agree |
| MISMATCH | One or more transaction fields differ |
| MISSING_INTERNAL | Internal trade record is missing |
| MISSING_EXTERNAL | External trade record is missing |
| DUPLICATE | Duplicate trade ID requires manual review |

## Sample Test Results

The synthetic test dataset contains 7 internal rows
and 6 external rows, covering 7 unique trade IDs.

- Matched transactions: 3
- Identified exceptions: 4
- Match rate: 42.9%
- All four predefined exception categories identified

The low sample match rate is intentional because
the dataset contains predefined exception scenarios.

## Getting Started

```bash
python -m pip install -r requirements.txt
python -m uvicorn app:app --host 0.0.0.0 --port 8000
```

Open the application on port 8000 and select
Load sample data to demonstrate reconciliation.

## Automated Testing

```bash
python -m unittest -v test_app
```

GitHub Actions automatically runs tests when code
is pushed or a pull request is created.

## Development Approach

This personal portfolio project was developed using
AI-assisted coding, combining financial transaction
knowledge with software engineering workflows.

The development process included requirements
definition, rule-based matching, manual validation,
exception reporting and continuous integration.

## Limitations

This is an educational prototype using synthetic data.
It does not process real customer information, perform
actual settlement or modify bank ledger records.

The reconciliation engine uses deterministic business
rules rather than machine learning.
