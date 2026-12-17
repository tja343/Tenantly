package com.tenantly.crm.messaging;

public record AccountCsvRow(int rowNumber, String name, String industry, String website, String phone,
    String parseError) { }
