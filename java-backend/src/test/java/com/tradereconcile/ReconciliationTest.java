package com.tradereconcile;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:recon_test;DB_CLOSE_DELAY=-1")
class ReconciliationTest {
    @Autowired BatchService service;
    @Autowired CsvLedgerParser parser;

    String sample(String file) throws Exception {
        return new ClassPathResource("samples/" + file)
            .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void sampleReconciliation() throws Exception {
        var result = service.run(sample("internal_sample.csv"),
            sample("external_sample.csv"));
        var s = result.get("summary");
        assertEquals(7, s.get("total").asInt());
        assertEquals(3, s.get("matched").asInt());
        assertEquals(4, s.get("exceptions").asInt());
        assertEquals(1, s.get("duplicates").asInt());
        assertEquals(1, s.get("mismatches").asInt());
        assertEquals(1, s.get("missing_internal").asInt());
        assertEquals(1, s.get("missing_external").asInt());
        assertEquals(42.9, s.get("match_rate").asDouble(), 0.001);
    }

    @Test
    void databaseAndExceptionWorkflow() throws Exception {
        var result = service.run(sample("internal_sample.csv"),
            sample("external_sample.csv"));
        String id = result.get("batch_id").asText();

        assertEquals(4, service.audit(id).size());
        assertEquals(7, service.get(id).get("results").size());

        var resolved = service.resolve(id, "FX-1004", "Reviewed settlement discrepancy");
        var row = resolved.get("results").get(3);
        assertEquals("MISMATCH", row.get("status").asText());
        assertEquals("RESOLVED", row.get("case_state").asText());
        assertEquals(5, service.audit(id).size());
        assertThrows(ResponseStatusException.class,
            () -> service.resolve(id, "FX-1004", "Duplicate resolution"));
        assertEquals(5, service.audit(id).size());
    }

    @Test
    void invalidHeadersRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> parser.parse("wrong,headers\n1,2", "Internal"));
    }

    @Test
    void negativeAmountRejected() {
        String csv = String.join(",", CsvLedgerParser.FIELDS)
            + "\nFX-1,USD/CNY,BUY,-10,7.2,2026-12-22";
        assertThrows(IllegalArgumentException.class,
            () -> parser.parse(csv, "Internal"));
    }

    @Test
    void decimalValuesNormalized() {
        String csv = String.join(",", CsvLedgerParser.FIELDS)
            + "\nFX-1,USD/CNY,BUY,10000.00,7.2020,2026-12-22";
        var row = parser.parse(csv, "Internal").get("FX-1").get(0);
        assertEquals("10000", row.get("amount"));
        assertEquals("7.202", row.get("rate"));
    }
}
