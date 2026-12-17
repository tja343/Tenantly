package com.tenantly.crm.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

public record TenantEventMessage(UUID eventId, UUID tenantId, UUID actorId, String type, JsonNode payload) { }
