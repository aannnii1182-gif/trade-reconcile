import unittest
from fastapi.testclient import TestClient
from app import app, FIELDS

class Tests(unittest.TestCase):
    def setUp(self):
        self.client=TestClient(app)
        self.sample=self.client.get("/api/sample").json()
    def tearDown(self): self.client.close()
    def run_sample(self):
        r=self.client.post("/api/reconcile",json=self.sample)
        self.assertEqual(r.status_code,200)
        return r.json()
    def test_home(self): self.assertEqual(self.client.get("/").status_code,200)
    def test_summary(self):
        s=self.run_sample()["summary"]
        self.assertEqual((s["total"],s["matched"],s["exceptions"],s["match_rate"]),(7,3,4,42.9))
    def test_duplicate(self):
        r={r["trade_id"]:r for r in self.run_sample()["results"]}
        self.assertEqual(r["FX-1007"]["status"],"DUPLICATE")
        self.assertEqual(r["FX-1007"]["internal_count"],2)
    def test_mismatch(self):
        r={r["trade_id"]:r for r in self.run_sample()["results"]}
        self.assertEqual(r["FX-1004"]["status"],"MISMATCH")
        self.assertIn("settlement_date",r["FX-1004"]["detail"])
    def test_missing(self):
        r={r["trade_id"]:r for r in self.run_sample()["results"]}
        self.assertEqual(r["FX-1005"]["status"],"MISSING_EXTERNAL")
        self.assertEqual(r["FX-1006"]["status"],"MISSING_INTERNAL")
    def test_decimal_equivalence(self):
        r={r["trade_id"]:r for r in self.run_sample()["results"]}
        self.assertEqual(r["FX-1001"]["status"],"MATCHED")
    def test_invalid_header(self):
        self.sample["internal_csv"]="x,y\n1,2"
        self.assertEqual(self.client.post("/api/reconcile",json=self.sample).status_code,422)
    def test_invalid_amount(self):
        self.sample["internal_csv"]=self.sample["internal_csv"].replace(",10000,",",-10000,",1)
        self.assertEqual(self.client.post("/api/reconcile",json=self.sample).status_code,422)
    def test_empty_ledgers(self):
        header=",".join(FIELDS)+"\n"
        self.assertEqual(self.client.post("/api/reconcile",json={"internal_csv":header,"external_csv":header}).json()["summary"]["total"],0)
    def test_invalid_date(self):
        self.sample["internal_csv"]=self.sample["internal_csv"].replace("2026-12-22","2026-02-30",1)
        self.assertEqual(self.client.post("/api/reconcile",json=self.sample).status_code,422)

if __name__=="__main__":unittest.main()
