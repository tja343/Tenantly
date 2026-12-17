package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.OpportunityStage;
import jakarta.validation.constraints.NotNull;

public record UpdateOpportunityStageRequest(@NotNull OpportunityStage stage) {
}
