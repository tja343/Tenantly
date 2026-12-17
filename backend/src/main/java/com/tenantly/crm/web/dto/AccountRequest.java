package com.tenantly.crm.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Map;

public record AccountRequest(
    @NotBlank @Size(max = 200) String name,
    @Size(max = 100) String industry,
    @Size(max = 255) String website,
    @Size(max = 50) String phone,
    @Min(0) BigDecimal annualRevenue,
    @Min(0) Integer employeeCount,
    @Size(max = 100) String billingCity,
    @Size(max = 100) String billingCountry,
    Map<String, Object> customFields
) {
    public AccountRequest(String name, String industry, String website, String phone, BigDecimal annualRevenue,
        Integer employeeCount, String billingCity, String billingCountry) {
        this(name, industry, website, phone, annualRevenue, employeeCount, billingCity, billingCountry, null);
    }
}
