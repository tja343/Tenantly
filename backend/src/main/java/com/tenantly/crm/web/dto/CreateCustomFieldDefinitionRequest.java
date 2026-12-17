package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record CreateCustomFieldDefinitionRequest(
    @NotNull CustomFieldObjectType objectType,
    @NotBlank @Pattern(regexp = "^[a-z][a-z0-9_]{0,63}$") String fieldKey,
    @NotBlank @Size(max = 120) String label,
    @NotNull CustomFieldType fieldType,
    boolean required,
    @Size(max = 100) List<@NotBlank @Size(max = 120) String> picklistOptions,
    Integer maxLength,
    BigDecimal min,
    BigDecimal max
) { }
