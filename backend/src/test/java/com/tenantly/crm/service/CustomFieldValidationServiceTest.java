package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomFieldValidationServiceTest {
    @Mock CustomFieldDefinitionRepository definitions;
    CustomFieldValidationService validation;
    UUID tenantId;

    @BeforeEach void setUp() { validation = new CustomFieldValidationService(definitions); tenantId = UUID.randomUUID(); }

    @Test void normalizesValidValuesAndEnforcesRequiredAndUnknownKeys() {
        var region = definition("region", CustomFieldType.PICKLIST, true, List.of("West", "East"), Map.of());
        when(definitions.findAllByTenantIdAndObjectTypeOrderByCreatedAtAscIdAsc(tenantId, CustomFieldObjectType.ACCOUNT))
            .thenReturn(List.of(region));

        assertThat(validation.validate(tenantId, CustomFieldObjectType.ACCOUNT, Map.of("region", "West")))
            .containsEntry("region", "West");
        assertThatThrownBy(() -> validation.validate(tenantId, CustomFieldObjectType.ACCOUNT, Map.of()))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("required");
        assertThatThrownBy(() -> validation.validate(tenantId, CustomFieldObjectType.ACCOUNT, Map.of("region", " ")))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("required");
        assertThatThrownBy(() -> validation.validate(tenantId, CustomFieldObjectType.ACCOUNT, Map.of("other", "x")))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("Unknown");
    }

    @Test void validatesPrimitiveTypesAndConfiguredBounds() {
        var seats = definition("seat_count", CustomFieldType.NUMBER, false, List.of(), Map.of("min", 1, "max", 20));
        assertThat(validation.validateValue(seats, 7)).isEqualTo(new BigDecimal("7"));
        assertThatThrownBy(() -> validation.validateValue(seats, 21))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("above the maximum");

        var launchDate = definition("launch_date", CustomFieldType.DATE, false, List.of(), Map.of());
        assertThat(validation.validateValue(launchDate, "2026-01-20")).isEqualTo("2026-01-20");
        assertThatThrownBy(() -> validation.validateValue(launchDate, "20/01/2026"))
            .isInstanceOf(InvalidCustomFieldException.class);
    }

    @Test void rejectsInvalidDefinitionRules() {
        assertThatThrownBy(() -> validation.validateOptions(CustomFieldType.PICKLIST, List.of()))
            .isInstanceOf(InvalidCustomFieldException.class);
        assertThat(validation.validateOptions(CustomFieldType.PICKLIST, List.of(" West ", "East")))
            .containsExactly("West", "East");
        assertThatThrownBy(() -> validation.validateRules(CustomFieldType.NUMBER, 10, null, null))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("maxLength");
        assertThatThrownBy(() -> validation.validateRules(CustomFieldType.NUMBER, null,
            new BigDecimal("10"), new BigDecimal("1")))
            .isInstanceOf(InvalidCustomFieldException.class).hasMessageContaining("min");
    }

    private CustomFieldDefinition definition(String key, CustomFieldType type, boolean required,
        List<String> options, Map<String, Object> rules) {
        return new CustomFieldDefinition(UUID.randomUUID(), tenantId, UUID.randomUUID(), UUID.randomUUID(),
            CustomFieldObjectType.ACCOUNT, key, key, type, required, options, rules);
    }
}
