package com.tenantly.crm.messaging;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

@Component
public class AccountCsvParser {
    private static final Set<String> REQUIRED_HEADERS = Set.of("name", "industry", "website", "phone");
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
        .setIgnoreEmptyLines(true).setTrim(true).get();

    public void validateHeader(String csv) {
        try (CSVParser parser = FORMAT.parse(new StringReader(stripBom(csv)))) {
            if (!parser.getHeaderMap().keySet().containsAll(REQUIRED_HEADERS)) {
                throw new IllegalArgumentException("CSV header must include name, industry, website, and phone");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Could not read CSV header", ex);
        }
    }

    public List<AccountCsvRow> parse(String csv) {
        try (CSVParser parser = FORMAT.parse(new StringReader(stripBom(csv)))) {
            if (!parser.getHeaderMap().keySet().containsAll(REQUIRED_HEADERS)) {
                throw new IllegalArgumentException("CSV header must include name, industry, website, and phone");
            }
            List<AccountCsvRow> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                int rowNumber = Math.toIntExact(record.getRecordNumber() + 1);
                if (!record.isConsistent()) {
                    rows.add(new AccountCsvRow(rowNumber, null, null, null, null,
                        "Expected " + parser.getHeaderMap().size() + " columns, received " + record.size()));
                } else {
                    rows.add(new AccountCsvRow(rowNumber, record.get("name"), record.get("industry"),
                        record.get("website"), record.get("phone"), null));
                }
            }
            return rows;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Could not parse CSV content", ex);
        }
    }

    private String stripBom(String csv) { return csv.startsWith("\uFEFF") ? csv.substring(1) : csv; }
}
