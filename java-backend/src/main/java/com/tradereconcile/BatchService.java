package com.tradereconcile;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class BatchService {
    private final ReconciliationService engine;
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public BatchService(ReconciliationService engine,
                        JdbcTemplate db, ObjectMapper json) {
        this.engine = engine;
        this.db = db;
        this.json = json;
    }

    @Transactional
    public ObjectNode run(String internal, String external) {
        ObjectNode result = json.valueToTree(engine.reconcile(internal, external));
        String id = UUID.randomUUID().toString();
        db.update("INSERT INTO recon_batches VALUES (?, ?, ?)",
            id, result.toString(), System.currentTimeMillis());

        for (JsonNode row : result.get("results")) {
            if (!row.get("status").asText().equals("MATCHED")) {
                String trade = row.get("trade_id").asText();
                db.update("INSERT INTO recon_cases VALUES (?, ?, 'OPEN', '')",
                    id, trade);
                log(id, trade, "OPENED", "Exception identified");
            }
        }
        return get(id);
    }

    public ObjectNode get(String id) {
        var payloads = db.query(
            "SELECT payload FROM recon_batches WHERE id=?",
            (rs, n) -> rs.getString(1), id);

        if (payloads.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found.");

        try {
            ObjectNode result = (ObjectNode) json.readTree(payloads.get(0));
            result.put("batch_id", id);

            Map<String, Map<String, String>> cases = new HashMap<>();
            db.query("SELECT trade_id, case_state, note FROM recon_cases WHERE batch_id=?",
                rs -> {
                    cases.put(rs.getString(1), Map.of(
                        "case_state", rs.getString(2),
                        "resolution_note", rs.getString(3)));
                }, id);

            for (JsonNode item : result.get("results")) {
                ObjectNode row = (ObjectNode) item;
                var c = cases.get(row.get("trade_id").asText());
                row.put("case_state", c == null ? "N/A" : c.get("case_state"));
                row.put("resolution_note", c == null ? "" : c.get("resolution_note"));
            }
            return result;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Stored result is invalid.", e);
        }
    }

    public List<Map<String, Object>> history() {
        return db.query(
            "SELECT id, created_ms FROM recon_batches ORDER BY created_ms DESC LIMIT 20",
            (rs, n) -> Map.of(
                "batch_id", rs.getString(1),
                "created_ms", rs.getLong(2)));
    }

    @Transactional
    public ObjectNode resolve(String id, String trade, String note) {
        if (note == null || note.isBlank() || note.trim().length() > 300)
            throw new IllegalArgumentException("Resolution note must contain 1-300 characters.");

        int changed = db.update(
            "UPDATE recon_cases SET case_state='RESOLVED', note=? "
                + "WHERE batch_id=? AND trade_id=? AND case_state='OPEN'",
            note.trim(), id, trade);

        if (changed != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Exception is not open or does not exist.");

        log(id, trade, "RESOLVED", note.trim());
        return get(id);
    }

    public List<Map<String, Object>> audit(String id) {
        return db.query(
            "SELECT trade_id, action, note, created_ms FROM recon_audit "
                + "WHERE batch_id=? ORDER BY id",
            (rs, n) -> Map.of(
                "trade_id", rs.getString(1),
                "action", rs.getString(2),
                "note", rs.getString(3),
                "created_ms", rs.getLong(4)), id);
    }

    private void log(String id, String trade, String action, String note) {
        db.update(
            "INSERT INTO recon_audit(batch_id,trade_id,action,note,created_ms) VALUES (?,?,?,?,?)",
            id, trade, action, note, System.currentTimeMillis());
    }
}
