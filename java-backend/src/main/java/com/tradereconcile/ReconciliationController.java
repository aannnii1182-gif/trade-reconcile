package com.tradereconcile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.node.ObjectNode;

@RestController
@RequestMapping("/api")
public class ReconciliationController {
    private final BatchService service;

    public ReconciliationController(BatchService service) {
        this.service = service;
    }

    public record Request(String internal_csv, String external_csv) {}
    public record Resolution(String note) {}

    @GetMapping("/sample")
    public Map<String, String> sample() throws IOException {
        return Map.of(
            "internal_csv", read("internal_sample.csv"),
            "external_csv", read("external_sample.csv"));
    }

    private String read(String name) throws IOException {
        return new ClassPathResource("samples/" + name)
            .getContentAsString(StandardCharsets.UTF_8);
    }

    @PostMapping("/reconcile")
    public ObjectNode reconcile(@RequestBody Request request) {
        return service.run(request.internal_csv(), request.external_csv());
    }

    @GetMapping("/batches")
    public List<Map<String, Object>> history() {
        return service.history();
    }

    @GetMapping("/batches/{id}")
    public ObjectNode get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping("/batches/{id}/cases/{trade}/resolve")
    public ObjectNode resolve(@PathVariable String id,
        @PathVariable String trade, @RequestBody Resolution resolution) {
        return service.resolve(id, trade, resolution.note());
    }

    @GetMapping("/batches/{id}/audit")
    public List<Map<String, Object>> audit(@PathVariable String id) {
        return service.audit(id);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalid(IllegalArgumentException e) {
        return ResponseEntity.unprocessableEntity()
            .body(Map.of("detail", e.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
            .body(Map.of("detail", Objects.toString(e.getReason(), "Request failed.")));
    }
}
