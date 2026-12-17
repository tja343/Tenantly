package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.Account;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.Map;

public record AccountResponse(
    UUID id,
    UUID tenantId,
    UUID ownerId,
    String name,
    String industry,
    String website,
    String phone,
    BigDecimal annualRevenue,
    Integer employeeCount,
    String billingCity,
    String billingCountry,
    Instant createdAt,
    Instant updatedAt,
    UUID createdBy,
    Map<String, Object> customFields
) {
    public static AccountResponse from(Account a) {
        return new AccountResponse(
            a.getId(),
            a.getTenantId(),
            a.getOwnerId(),
            a.getName(),
            a.getIndustry(),
            a.getWebsite(),
            a.getPhone(),
            a.getAnnualRevenue(),
            a.getEmployeeCount(),
            a.getBillingCity(),
            a.getBillingCountry(),
            a.getCreatedAt(),
            a.getUpdatedAt(),
            a.getCreatedBy(),
            a.getCustomFields()
        );
    }
}
