# Trade Reconcile
Independent AI-assisted educational project for post-trade FX operations. Not connected to any bank or real-money system. Synthetic data only.

## Run
```bash
python -m pip install -r requirements.txt
python -m uvicorn app:app --host 0.0.0.0 --port 8000
```
Open the forwarded port in Codespaces or http://localhost:8000 locally. API docs at /docs. Click Load sample data, then Run reconciliation.

## Workflow
Two synthetic CSV ledgers -> POST /api/reconcile -> validate schema and values -> group by trade_id -> detect duplicates, missing trades and field mismatches -> summary and exceptions -> downloadable exception CSV.
Fields: trade_id,currency_pair,side,amount,rate,settlement_date.
Uses Python's csv parser, Decimal for normalized numeric equality, FastAPI REST API, HTML/CSS/JS. No pandas dependency, database, authentication, or actual settlement. All rows are processed in memory. Exact field matching, no tolerance or fuzzy match; duplicate IDs are manually reviewed.

## Sample expectation
7 internal rows, 6 external rows, 7 unique trade IDs. 3 matched, 4 exceptions (one field mismatch, one missing internal, one missing external, one duplicate). Match rate 42.9%.

## Test
```bash
python -m unittest -v test_app
```
Ten automated tests check matching, precision, duplicates, missing sides, validation and API behavior. The same command can be run in GitHub Actions.
