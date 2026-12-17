package com.tenantly.crm.service;

import com.tenantly.crm.domain.CustomFieldDefinition;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.CustomFieldType;
import com.tenantly.crm.repository.CustomFieldDefinitionRepository;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CustomFieldValidationService {
    private final CustomFieldDefinitionRepository definitions;

    public CustomFieldValidationService(CustomFieldDefinitionRepository definitions) {
        this.definitions = definitions;
    }

    public Map<String, Object> validate(UUID tenantId, CustomFieldObjectType objectType, Map<String, Object> values) {
        // The repository read is transactional on its own. Keeping validation outside a transaction
        // lets bulk import record one invalid row without marking the whole import transaction rollback-only.
        Map<String, Object> submitted = values == null ? Map.of() : values;
        List<CustomFieldDefinition> fields = definitions.findAllByTenantIdAndObjectTypeOrderByCreatedAtAscIdAsc(
            tenantId, objectType);
        Map<String, CustomFieldDefinition> byKey = new LinkedHashMap<>();
        fields.forEach(field -> byKey.put(field.getFieldKey(), field));

        for (String key : submitted.keySet()) {
            if (!byKey.containsKey(key)) {
                throw new InvalidCustomFieldException("Unknown custom field: " + key);
            }
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        for (CustomFieldDefinition field : fields) {
            boolean present = submitted.containsKey(field.getFieldKey()) && submitted.get(field.getFieldKey()) != null;
            Object value = submitted.get(field.getFieldKey());
            if (!present) {
                if (field.isRequired()) {
                    throw new InvalidCustomFieldException("Custom field '" + field.getFieldKey() + "' is required");
                }
                continue;
            }
            if (field.isRequired() && value instanceof String string && string.isBlank()) {
                throw new InvalidCustomFieldException("Custom field '" + field.getFieldKey() + "' is required");
            }
            Object normalizedValue = validateValue(field, value);
            normalized.put(field.getFieldKey(), normalizedValue);
        }
        return normalized;
    }

    public Object validateFilterValue(CustomFieldDefinition field, String value) {
        Object typed = switch (field.getFieldType()) {
            case TEXT, PICKLIST, DATE -> value;
            case NUMBER -> parseNumber(value, field.getFieldKey());
            case BOOLEAN -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new InvalidCustomFieldException("Filter value must be true or false");
                }
                yield Boolean.valueOf(value);
            }
        };
        return validateValue(field, typed);
    }

    public Object validateValue(CustomFieldDefinition field, Object value) {
        try {
            return switch (field.getFieldType()) {
                case TEXT -> validateText(field, value);
                case NUMBER -> validateNumber(field, value);
                case DATE -> validateDate(field, value);
                case BOOLEAN -> {
                    if (!(value instanceof Boolean)) throw invalid(field, "must be a boolean");
                    yield value;
                }
                case PICKLIST -> {
                    if (!(value instanceof String string)) throw invalid(field, "must be a picklist option");
                    if (!field.getPicklistOptions().contains(string)) throw invalid(field, "is not an allowed option");
                    yield string;
                }
            };
        } catch (InvalidCustomFieldException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw invalid(field, "has an invalid value");
        }
    }

    public List<String> validateOptions(CustomFieldType type, List<String> options) {
        if (options != null && options.stream().anyMatch(java.util.Objects::isNull)) {
            throw new InvalidCustomFieldException("Picklist options cannot be null");
        }
        List<String> values = options == null ? List.of() : options.stream().map(String::trim).toList();
        if (type == CustomFieldType.PICKLIST && values.isEmpty()) {
            throw new InvalidCustomFieldException("Picklist fields require at least one option");
        }
        if (type != CustomFieldType.PICKLIST && !values.isEmpty()) {
            throw new InvalidCustomFieldException("Only picklist fields can define options");
        }
        if (values.stream().distinct().count() != values.size()) {
            throw new InvalidCustomFieldException("Picklist options must be unique");
        }
        if (values.stream().anyMatch(String::isBlank)) {
            throw new InvalidCustomFieldException("Picklist options cannot be blank");
        }
        return values;
    }

    public Map<String, Object> validateRules(CustomFieldType type, Integer maxLength,
        BigDecimal min, BigDecimal max) {
        if (maxLength != null && (type != CustomFieldType.TEXT || maxLength < 1 || maxLength > 10000)) {
            throw new InvalidCustomFieldException("maxLength is only supported for text fields (1-10000)");
        }
        if ((min != null || max != null) && type != CustomFieldType.NUMBER) {
            throw new InvalidCustomFieldException("min and max are only supported for number fields");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new InvalidCustomFieldException("min must be less than or equal to max");
        }
        Map<String, Object> rules = new LinkedHashMap<>();
        if (maxLength != null) rules.put("maxLength", maxLength);
        if (min != null) rules.put("min", min);
        if (max != null) rules.put("max", max);
        return rules;
    }

    private String validateText(CustomFieldDefinition field, Object value) {
        if (!(value instanceof String string)) throw invalid(field, "must be text");
        Object maxLength = field.getValidationRules().get("maxLength");
        int limit = maxLength instanceof Number max ? max.intValue() : 10000;
        if (string.length() > limit) throw invalid(field, "is too long");
        return string;
    }

    private BigDecimal validateNumber(CustomFieldDefinition field, Object value) {
        if (!(value instanceof Number number)) throw invalid(field, "must be a number");
        BigDecimal decimal = new BigDecimal(number.toString());
        BigDecimal min = decimalRule(field, "min");
        BigDecimal max = decimalRule(field, "max");
        if (min != null && decimal.compareTo(min) < 0) throw invalid(field, "is below the minimum");
        if (max != null && decimal.compareTo(max) > 0) throw invalid(field, "is above the maximum");
        return decimal;
    }

    private String validateDate(CustomFieldDefinition field, Object value) {
        if (!(value instanceof String string)) throw invalid(field, "must be an ISO date (YYYY-MM-DD)");
        try { return LocalDate.parse(string).toString(); }
        catch (DateTimeParseException ex) { throw invalid(field, "must be an ISO date (YYYY-MM-DD)"); }
    }

    private BigDecimal parseNumber(String value, String key) {
        try { return new BigDecimal(value); }
        catch (NumberFormatException ex) { throw new InvalidCustomFieldException("Filter value for '" + key + "' must be numeric"); }
    }

    private BigDecimal decimalRule(CustomFieldDefinition field, String key) {
        Object value = field.getValidationRules().get(key);
        return value instanceof Number number ? new BigDecimal(number.toString()) : null;
    }

    private InvalidCustomFieldException invalid(CustomFieldDefinition field, String reason) {
        return new InvalidCustomFieldException("Custom field '" + field.getFieldKey() + "' " + reason);
    }
}
