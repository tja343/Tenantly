package com.tenantly.crm.web.dto;

import java.time.Instant;
import java.util.UUID;

public record ConvertLeadResponse(
    UUID leadId,
    AccountResponse account,
    ContactResponse contact,
    OpportunityResponse opportunity,
    Instant convertedAt
) {
}
