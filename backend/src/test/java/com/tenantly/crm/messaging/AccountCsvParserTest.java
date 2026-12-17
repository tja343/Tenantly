package com.tenantly.crm.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AccountCsvParserTest {
    private final AccountCsvParser parser = new AccountCsvParser();

    @Test void supportsBomQuotedValuesAndReportsPhysicalDataRowNumbers() {
        var rows = parser.parse("\uFEFFname,industry,website,phone\r\n\"Acme, Inc.\",Technology,https://acme.example,555-0100\r\n");

        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().rowNumber()).isEqualTo(2);
        assertThat(rows.getFirst().name()).isEqualTo("Acme, Inc.");
        assertThat(rows.getFirst().industry()).isEqualTo("Technology");
    }

    @Test void rejectsFilesWithoutTheRequiredColumns() {
        assertThatThrownBy(() -> parser.validateHeader("name,phone\nAcme,555-0100"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("name, industry, website, and phone");
    }
}
