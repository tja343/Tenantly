package com.tenantly.crm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.domain.AccountImportJob;
import com.tenantly.crm.domain.AuditLog;
import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.domain.ImportRowError;
import com.tenantly.crm.messaging.AccountCsvParser;
import com.tenantly.crm.messaging.AccountCsvRow;
import com.tenantly.crm.messaging.TenantEventMessage;
import com.tenantly.crm.repository.AccountImportJobRepository;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.AuditLogRepository;
import com.tenantly.crm.repository.ImportRowErrorRepository;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantEventProcessor {
    private static final Logger log = LoggerFactory.getLogger(TenantEventProcessor.class);
    private final JdbcTemplate jdbc;
    private final AuditLogRepository auditLogs;
    private final AccountImportJobRepository importJobs;
    private final ImportRowErrorRepository importErrors;
    private final AccountRepository accounts;
    private final AccountCsvParser csvParser;
    private final CustomFieldValidationService customFieldValidation;
    private final ObjectMapper objectMapper;
    private final EmailNotificationService notifications;

    public TenantEventProcessor(JdbcTemplate jdbc, AuditLogRepository auditLogs,
        AccountImportJobRepository importJobs, ImportRowErrorRepository importErrors, AccountRepository accounts,
        AccountCsvParser csvParser, CustomFieldValidationService customFieldValidation, ObjectMapper objectMapper,
        EmailNotificationService notifications) {
        this.jdbc = jdbc; this.auditLogs = auditLogs; this.importJobs = importJobs; this.importErrors = importErrors;
        this.accounts = accounts; this.csvParser = csvParser; this.customFieldValidation = customFieldValidation;
        this.objectMapper = objectMapper; this.notifications = notifications;
    }

    @Transactional
    public void process(TenantEventMessage event) {
        if (!markProcessed(event)) return;
        switch (event.type()) {
            case "AUDIT_LOG_CREATED" -> persistAuditLog(event);
            case "ACCOUNT_CSV_IMPORT_REQUESTED" -> importAccounts(event);
            case "EMAIL_NOTIFICATION_REQUESTED" -> notifications.sendStub(event);
            default -> throw new IllegalArgumentException("Unsupported tenant event type: " + event.type());
        }
    }

    @Transactional
    public void markDeadLetteredImport(TenantEventMessage event) {
        if (!event.type().equals("ACCOUNT_CSV_IMPORT_REQUESTED")) return;
        JsonNode payload = event.payload();
        UUID jobId = UUID.fromString(payload.path("importJobId").asText());
        importJobs.findByIdAndTenantId(jobId, event.tenantId()).ifPresent(job -> job.fail(Instant.now()));
        log.error("Import job moved to dead-letter queue tenantId={} importJobId={} eventId={}",
            event.tenantId(), jobId, event.eventId());
    }

    private boolean markProcessed(TenantEventMessage event) {
        return jdbc.update("INSERT INTO processed_events (tenant_id, event_id) VALUES (?, ?) " +
                "ON CONFLICT (tenant_id, event_id) DO NOTHING", event.tenantId(), event.eventId()) == 1;
    }

    private void persistAuditLog(TenantEventMessage event) {
        JsonNode payload = event.payload();
        JsonNode details = payload.path("details");
        try {
            auditLogs.save(new AuditLog(event.eventId(), event.tenantId(), event.actorId(),
                CrmEntityType.valueOf(payload.path("entityType").asText()),
                UUID.fromString(payload.path("entityId").asText()), payload.path("action").asText(),
                details.isMissingNode() ? "{}" : objectMapper.writeValueAsString(details)));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid audit event payload", ex);
        }
    }

    private void importAccounts(TenantEventMessage event) {
        UUID jobId = UUID.fromString(event.payload().path("importJobId").asText());
        AccountImportJob job = importJobs.findByIdAndTenantId(jobId, event.tenantId())
            .orElseThrow(() -> new IllegalArgumentException("Import job does not exist for event tenant"));
        job.start();
        var rows = csvParser.parse(job.getSourceCsv());
        int succeeded = 0;
        int failed = 0;
        for (AccountCsvRow row : rows) {
            if (row.parseError() != null) {
                saveRowError(job, event.actorId(), row, "INVALID_ROW", row.parseError());
                failed++;
                continue;
            }
            String validationError = validate(row);
            if (validationError != null) {
                saveRowError(job, event.actorId(), row, "INVALID_ROW", validationError);
                failed++;
                continue;
            }
            try {
                Account account = new Account(UUID.randomUUID(), event.tenantId(), event.actorId(), event.actorId(), row.name().trim());
                account.setIndustry(blankToNull(row.industry()));
                account.setWebsite(blankToNull(row.website()));
                account.setPhone(blankToNull(row.phone()));
                account.setCustomFields(customFieldValidation.validate(event.tenantId(), CustomFieldObjectType.ACCOUNT, Map.of()));
                accounts.save(account);
                succeeded++;
            } catch (InvalidCustomFieldException ex) {
                saveRowError(job, event.actorId(), row, "RECORD_REJECTED", ex.getMessage());
                failed++;
            }
        }
        job.complete(rows.size(), succeeded, failed, Instant.now());
        auditLogs.save(new AuditLog(UUID.randomUUID(), event.tenantId(), event.actorId(), CrmEntityType.ACCOUNT,
            job.getId(), "CSV_IMPORT", json(Map.of("total", rows.size(), "succeeded", succeeded, "failed", failed))));
    }

    private String validate(AccountCsvRow row) {
        if (row.name() == null || row.name().isBlank()) return "Account name is required";
        if (row.name().trim().length() > 200) return "Account name exceeds 200 characters";
        if (row.industry() != null && row.industry().length() > 100) return "Industry exceeds 100 characters";
        if (row.website() != null && row.website().length() > 255) return "Website exceeds 255 characters";
        if (row.phone() != null && row.phone().length() > 50) return "Phone exceeds 50 characters";
        return null;
    }

    private void saveRowError(AccountImportJob job, UUID actorId, AccountCsvRow row, String code, String message) {
        importErrors.save(new ImportRowError(UUID.randomUUID(), job.getTenantId(), job.getOwnerId(), actorId,
            job.getId(), row.rowNumber(), code, message));
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }

    private String json(Map<String, Object> value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception ex) { return "{}"; }
    }
}
