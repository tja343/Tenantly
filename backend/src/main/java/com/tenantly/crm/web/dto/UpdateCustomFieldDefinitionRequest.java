package com.tenantly.crm.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record UpdateCustomFieldDefinitionRequest(
    @NotBlank @Size(max = 120) String label,
    boolean required,
    @Size(max = 100) List<@NotBlank @Size(max = 120) String> picklistOptions,
    Integer maxLength,
    BigDecimal min,
    BigDecimal max
) { }
