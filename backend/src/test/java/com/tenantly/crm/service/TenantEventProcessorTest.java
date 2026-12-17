package com.tenantly.crm.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.domain.AccountImportJob;
import com.tenantly.crm.domain.ImportJobStatus;
import com.tenantly.crm.domain.Account;
import com.tenantly.crm.messaging.AccountCsvParser;
import com.tenantly.crm.messaging.AccountCsvRow;
import com.tenantly.crm.messaging.TenantEventMessage;
import com.tenantly.crm.repository.AccountImportJobRepository;
import com.tenantly.crm.repository.AccountRepository;
import com.tenantly.crm.repository.AuditLogRepository;
import com.tenantly.crm.repository.ImportRowErrorRepository;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class TenantEventProcessorTest {
    @Test void duplicateAuditDeliveryIsAppliedOnlyOnce() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogRepository auditLogs = mock(AuditLogRepository.class);
        var processor = new TenantEventProcessor(jdbc, auditLogs, mock(AccountImportJobRepository.class),
            mock(ImportRowErrorRepository.class), mock(AccountRepository.class), mock(AccountCsvParser.class),
            mock(CustomFieldValidationService.class), new ObjectMapper(), mock(EmailNotificationService.class));
        UUID tenantId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        var payload = new ObjectMapper().readTree("""
            {"entityType":"ACCOUNT","entityId":"%s","action":"CREATE","details":{"name":"Acme"}}
            """.formatted(UUID.randomUUID()));
        var event = new TenantEventMessage(eventId, tenantId, actorId, "AUDIT_LOG_CREATED", payload);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1, 0);

        processor.process(event);
        processor.process(event);

        verify(auditLogs, times(1)).save(any(com.tenantly.crm.domain.AuditLog.class));
    }

    @Test void importPersistsValidRowsAndReturnsRowLevelValidationErrors() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogRepository auditLogs = mock(AuditLogRepository.class);
        AccountImportJobRepository jobs = mock(AccountImportJobRepository.class);
        ImportRowErrorRepository rowErrors = mock(ImportRowErrorRepository.class);
        AccountRepository accounts = mock(AccountRepository.class);
        AccountCsvParser parser = mock(AccountCsvParser.class);
        CustomFieldValidationService validation = mock(CustomFieldValidationService.class);
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        var job = new AccountImportJob(jobId, tenantId, actorId, actorId, "account import csv");
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jobs.findByIdAndTenantId(jobId, tenantId)).thenReturn(Optional.of(job));
        when(parser.parse(job.getSourceCsv())).thenReturn(List.of(
            new AccountCsvRow(2, "Acme", "Software", "https://acme.example", null, null),
            new AccountCsvRow(3, " ", null, null, null, null)));
        when(validation.validate(tenantId, com.tenantly.crm.domain.CustomFieldObjectType.ACCOUNT, Map.of()))
            .thenReturn(Map.of());
        when(accounts.save(any(Account.class))).thenAnswer(call -> call.getArgument(0));
        var processor = new TenantEventProcessor(jdbc, auditLogs, jobs, rowErrors, accounts, parser, validation,
            new ObjectMapper(), mock(EmailNotificationService.class));
        var payload = new ObjectMapper().readTree("{\"importJobId\":\"%s\"}".formatted(jobId));
        var event = new TenantEventMessage(UUID.randomUUID(), tenantId, actorId,
            "ACCOUNT_CSV_IMPORT_REQUESTED", payload);

        processor.process(event);

        org.assertj.core.api.Assertions.assertThat(job.getStatus()).isEqualTo(ImportJobStatus.COMPLETED);
        org.assertj.core.api.Assertions.assertThat(job.getRowsTotal()).isEqualTo(2);
        org.assertj.core.api.Assertions.assertThat(job.getRowsSucceeded()).isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(job.getRowsFailed()).isEqualTo(1);
        org.mockito.Mockito.verify(accounts).save(any(Account.class));
        org.mockito.Mockito.verify(rowErrors).save(any(com.tenantly.crm.domain.ImportRowError.class));
        org.mockito.Mockito.verify(auditLogs).save(any(com.tenantly.crm.domain.AuditLog.class));
    }
}
