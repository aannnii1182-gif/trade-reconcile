package com.tradereconcile;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Component;

@Component
public class CsvLedgerParser {
    public static final List<String> FIELDS = List.of(
        "trade_id", "currency_pair", "side",
        "amount", "rate", "settlement_date");

    public Map<String, List<Map<String, String>>> parse(
            String input, String source) {

        if (input == null || input.isBlank() || input.length() > 250000)
            throw new IllegalArgumentException(source + ": invalid CSV size.");

        Map<String, List<Map<String, String>>> ledger = new TreeMap<>();

        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW)
                .get()
                .parse(new StringReader(input.replaceFirst("^\uFEFF", "")))) {

            if (parser.getHeaderNames().size() != FIELDS.size()
                    || !new HashSet<>(parser.getHeaderNames())
                    .equals(new HashSet<>(FIELDS)))
                throw new IllegalArgumentException(source + ": incorrect headers.");

            int count = 0;
            for (CSVRecord row : parser) {
                if (++count > 1000)
                    throw new IllegalArgumentException(source + ": maximum 1000 rows.");
                if (row.size() != FIELDS.size())
                    throw new IllegalArgumentException(source + ": incorrect columns.");

                Map<String, String> trade = new LinkedHashMap<>();
                for (String field : FIELDS)
                    trade.put(field, row.get(field).trim());

                if (!trade.get("trade_id").matches("[A-Za-z0-9_-]{1,60}")
                    || !trade.get("currency_pair").matches("[A-Z]{3}/[A-Z]{3}")
                    || !Set.of("BUY", "SELL").contains(trade.get("side")))
                    throw new IllegalArgumentException(source + ": invalid trade identity.");

                for (String key : List.of("amount", "rate")) {
                    String raw = trade.get(key);
                    if (!raw.matches("[0-9]{1,14}(\\.[0-9]{1,8})?"))
                        throw new IllegalArgumentException(source + ": invalid " + key);
                    BigDecimal n = new BigDecimal(raw);
                    if (n.signum() <= 0)
                        throw new IllegalArgumentException(source + ": invalid " + key);
                    trade.put(key, n.stripTrailingZeros().toPlainString());
                }

                try {
                    String date = trade.get("settlement_date");
                    if (!date.matches("\\d{4}-\\d{2}-\\d{2}"))
                        throw new IllegalArgumentException();
                    trade.put("settlement_date", LocalDate.parse(date).toString());
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(source + ": invalid settlement date.");
                }

                ledger.computeIfAbsent(trade.get("trade_id"),
                    k -> new ArrayList<>()).add(trade);
            }
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalArgumentException(source + ": malformed CSV.");
        }
        return ledger;
    }
}
