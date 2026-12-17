package com.tenantly.crm.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ConvertLeadRequest(
    boolean createOpportunity,
    @Size(max = 200) String opportunityName,
    @Min(0) BigDecimal opportunityAmount,
    LocalDate closeDate
) {
}
