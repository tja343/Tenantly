package com.tenantly.crm.service;

import com.tenantly.crm.config.MessagingProperties;
import com.tenantly.crm.domain.AccountImportJob;
import com.tenantly.crm.messaging.AccountCsvParser;
import com.tenantly.crm.repository.AccountImportJobRepository;
import com.tenantly.crm.repository.ImportRowErrorRepository;
import com.tenantly.crm.security.SecurityUtils;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.ImportJobResponse;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountImportService {
    private final AccountImportJobRepository jobs;
    private final ImportRowErrorRepository errors;
    private final AccountCsvParser csvParser;
    private final TenantOutboxService outbox;
    private final MessagingProperties properties;

    public AccountImportService(AccountImportJobRepository jobs, ImportRowErrorRepository errors,
        AccountCsvParser csvParser, TenantOutboxService outbox, MessagingProperties properties) {
        this.jobs = jobs; this.errors = errors; this.csvParser = csvParser; this.outbox = outbox; this.properties = properties;
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional
    public ImportJobResponse submitAccounts(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file is required");
        if (file.getSize() > properties.maxCsvSizeBytes()) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "CSV file exceeds the configured size limit");
        }
        String csv;
        try { csv = new String(file.getBytes(), StandardCharsets.UTF_8); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read CSV file", ex); }
        try { csvParser.validateHeader(csv); }
        catch (IllegalArgumentException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex); }

        UUID tenantId = TenantContext.requireTenantId();
        UUID actorId = SecurityUtils.currentUserId();
        AccountImportJob job = jobs.save(new AccountImportJob(UUID.randomUUID(), tenantId, actorId, actorId, csv));
        outbox.enqueue("ACCOUNT_CSV_IMPORT_REQUESTED", Map.of("importJobId", job.getId().toString()));
        return ImportJobResponse.from(job, java.util.List.of());
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public ImportJobResponse get(UUID id) {
        UUID tenantId = TenantContext.requireTenantId();
        AccountImportJob job = jobs.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Import job not found"));
        return ImportJobResponse.from(job,
            errors.findAllByTenantIdAndImportJobIdOrderByRowNumberAsc(tenantId, id));
    }
}
