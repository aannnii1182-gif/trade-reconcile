"""Educational two-ledger FX reconciliation. Use synthetic data only."""
from pathlib import Path
from decimal import Decimal, InvalidOperation
from datetime import date
from collections import defaultdict, Counter
import csv, io, re
from fastapi import FastAPI, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

BASE = Path(__file__).parent
FIELDS = ("trade_id","currency_pair","side","amount","rate","settlement_date")
app = FastAPI(title="Trade Reconcile", version="1.0",
              description="Synthetic FX trade reconciliation and exception reporting.")
class ReconcileRequest(BaseModel):
    internal_csv: str = Field(min_length=1,max_length=250000)
    external_csv: str = Field(min_length=1,max_length=250000)

def parse_csv(text, source):
    rows=defaultdict(list)
    try:
        reader=csv.DictReader(io.StringIO(text.lstrip("\ufeff")),strict=True)
        if reader.fieldnames is None or len(reader.fieldnames)!=len(FIELDS) or set(reader.fieldnames)!=set(FIELDS):
            raise ValueError(f"{source}: expected columns {', '.join(FIELDS)}.")
        for i, row in enumerate(reader,start=2):
            if i>1001: raise ValueError(f"{source}: maximum 1,000 records.")
            if None in row or any(row.get(k) is None for k in FIELDS):
                raise ValueError(f"{source} row {i}: wrong number of columns.")
            r={k:row[k].strip() for k in FIELDS}
            if not re.fullmatch(r"[A-Za-z0-9_-]{1,60}",r["trade_id"]):
                raise ValueError(f"{source} row {i}: invalid trade_id.")
            if not re.fullmatch(r"[A-Z]{3}/[A-Z]{3}",r["currency_pair"]) or r["side"] not in ("BUY","SELL"):
                raise ValueError(f"{source} row {i}: invalid pair or side.")
            for k in ("amount","rate"):
                try:
                    if not re.fullmatch(r"[0-9]{1,14}(?:\.[0-9]{1,8})?",r[k]): raise ValueError()
                    n=Decimal(r[k])
                    if n<=0: raise ValueError()
                    r[k]=format(n.normalize(),"f")
                except (InvalidOperation,ValueError):
                    raise ValueError(f"{source} row {i}: invalid {k}.")
            try: r["settlement_date"]=date.fromisoformat(r["settlement_date"]).isoformat()
            except ValueError: raise ValueError(f"{source} row {i}: invalid settlement_date.")
            rows[r["trade_id"]].append(r)
    except csv.Error as e:
        raise ValueError(f"{source}: malformed CSV.") from e
    return rows

def reconcile(left,right):
    results=[]
    for key in sorted(left.keys()|right.keys()):
        a,b=left.get(key,[]),right.get(key,[])
        if len(a)>1 or len(b)>1:
            status="DUPLICATE"
            detail=f"Internal occurrences: {len(a)}; external occurrences: {len(b)}. Manual review."
        elif not a:
            status="MISSING_INTERNAL";detail="External trade absent from internal ledger."
        elif not b:
            status="MISSING_EXTERNAL";detail="Internal trade absent from external ledger."
        else:
            changes=[f"{k}: {a[0][k]} vs {b[0][k]}" for k in FIELDS[1:] if a[0][k]!=b[0][k]]
            status="MISMATCH" if changes else "MATCHED"
            detail="; ".join(changes) if changes else "All fields agree."
        results.append(dict(trade_id=key,status=status,detail=detail,
                            internal=a[0] if len(a)==1 else None,
                            external=b[0] if len(b)==1 else None,
                            internal_count=len(a),external_count=len(b)))
    c=Counter(r["status"] for r in results)
    total=len(results)
    summary=dict(total=total,matched=c["MATCHED"],mismatches=c["MISMATCH"],
        missing_internal=c["MISSING_INTERNAL"],missing_external=c["MISSING_EXTERNAL"],
        duplicates=c["DUPLICATE"],exceptions=total-c["MATCHED"],
        match_rate=round(c["MATCHED"]/total*100,1) if total else 0,
        internal_rows=sum(map(len,left.values())),external_rows=sum(map(len,right.values())))
    return {"summary":summary,"results":results}

@app.get("/")
def home(): return FileResponse(BASE/"index.html")
@app.get("/api/sample")
def sample():
    return {"internal_csv":(BASE/"internal_sample.csv").read_text(),
            "external_csv":(BASE/"external_sample.csv").read_text()}
@app.post("/api/reconcile")
def run(request: ReconcileRequest):
    try: return reconcile(parse_csv(request.internal_csv,"Internal"),parse_csv(request.external_csv,"External"))
    except ValueError as e: raise HTTPException(422,str(e))
