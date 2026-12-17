package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.OpportunityStage;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.Map;

public record OpportunityRequest(
    @NotNull UUID accountId,
    UUID primaryContactId,
    @NotBlank @Size(max = 200) String name,
    OpportunityStage stage,
    @Min(0) BigDecimal amount,
    @Min(0) @Max(100) Integer probability,
    LocalDate closeDate,
    String description,
    Map<String, Object> customFields
) {
    public OpportunityRequest(UUID accountId, UUID primaryContactId, String name, OpportunityStage stage,
        BigDecimal amount, Integer probability, LocalDate closeDate, String description) {
        this(accountId, primaryContactId, name, stage, amount, probability, closeDate, description, null);
    }
}
