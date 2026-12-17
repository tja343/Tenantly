package com.tenantly.crm.web.controller;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.service.AuditLogService;
import com.tenantly.crm.web.dto.AuditLogResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/audit-logs")
@Tag(name = "Audit logs")
public class AuditLogController {
    private final AuditLogService service;
    public AuditLogController(AuditLogService service) { this.service = service; }
    @GetMapping public List<AuditLogResponse> list(@RequestParam(required = false) CrmEntityType entityType,
        @RequestParam(required = false) UUID entityId) {
        if ((entityType == null) != (entityId == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "entityType and entityId must be provided together");
        }
        return entityType == null ? service.listRecent() : service.listForEntity(entityType, entityId);
    }
}
