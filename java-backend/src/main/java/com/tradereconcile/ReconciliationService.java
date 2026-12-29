package com.tradereconcile;

import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class ReconciliationService {
    private final CsvLedgerParser parser;

    public ReconciliationService(CsvLedgerParser parser) {
        this.parser = parser;
    }

    public Map<String, Object> reconcile(String internal, String external) {
        var left = parser.parse(internal, "Internal");
        var right = parser.parse(external, "External");
        Set<String> ids = new TreeSet<>(left.keySet());
        ids.addAll(right.keySet());

        List<Map<String, Object>> results = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();

        for (String id : ids) {
            var a = left.getOrDefault(id, List.of());
            var b = right.getOrDefault(id, List.of());
            String status;
            String detail;

            if (a.size() > 1 || b.size() > 1) {
                status = "DUPLICATE";
                detail = "Internal occurrences: " + a.size()
                    + "; external occurrences: " + b.size() + ". Manual review.";
            } else if (a.isEmpty()) {
                status = "MISSING_INTERNAL";
                detail = "External trade absent from internal ledger.";
            } else if (b.isEmpty()) {
                status = "MISSING_EXTERNAL";
                detail = "Internal trade absent from external ledger.";
            } else {
                List<String> differences = new ArrayList<>();
                for (String field : CsvLedgerParser.FIELDS.subList(1, 6)) {
                    String x = a.get(0).get(field);
                    String y = b.get(0).get(field);
                    if (!x.equals(y))
                        differences.add(field + ": " + x + " vs " + y);
                }
                status = differences.isEmpty() ? "MATCHED" : "MISMATCH";
                detail = differences.isEmpty() ? "All fields agree."
                    : String.join("; ", differences);
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("trade_id", id);
            row.put("status", status);
            row.put("detail", detail);
            row.put("internal", a.size() == 1 ? a.get(0) : null);
            row.put("external", b.size() == 1 ? b.get(0) : null);
            row.put("internal_count", a.size());
            row.put("external_count", b.size());
            results.add(row);
            counts.merge(status, 1, Integer::sum);
        }

        int total = ids.size();
        int matched = counts.getOrDefault("MATCHED", 0);

        Map<String, Object> summary = Map.of(
            "total", total,
            "matched", matched,
            "exceptions", total - matched,
            "mismatches", counts.getOrDefault("MISMATCH", 0),
            "duplicates", counts.getOrDefault("DUPLICATE", 0),
            "missing_internal", counts.getOrDefault("MISSING_INTERNAL", 0),
            "missing_external", counts.getOrDefault("MISSING_EXTERNAL", 0),
            "match_rate", total == 0 ? 0.0 : Math.round(matched * 1000.0 / total) / 10.0,
            "internal_rows", left.values().stream().mapToInt(List::size).sum(),
            "external_rows", right.values().stream().mapToInt(List::size).sum()
        );
        return Map.of("summary", summary, "results", results);
    }
}
