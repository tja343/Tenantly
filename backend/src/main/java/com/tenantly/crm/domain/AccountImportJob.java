package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "import_jobs")
public class AccountImportJob extends TenantScopedEntity {
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ImportJobStatus status = ImportJobStatus.QUEUED;
    @Column(name = "source_csv", nullable = false, columnDefinition = "TEXT")
    private String sourceCsv;
    @Column(name = "rows_total", nullable = false)
    private int rowsTotal;
    @Column(name = "rows_succeeded", nullable = false)
    private int rowsSucceeded;
    @Column(name = "rows_failed", nullable = false)
    private int rowsFailed;
    @Column(name = "completed_at")
    private Instant completedAt;

    protected AccountImportJob() { }

    public AccountImportJob(UUID id, UUID tenantId, UUID ownerId, UUID createdBy, String sourceCsv) {
        super(id, tenantId, ownerId, createdBy);
        this.sourceCsv = sourceCsv;
    }

    public void start() { status = ImportJobStatus.PROCESSING; }
    public void complete(int total, int succeeded, int failed, Instant now) {
        rowsTotal = total; rowsSucceeded = succeeded; rowsFailed = failed;
        completedAt = now; status = ImportJobStatus.COMPLETED;
    }
    public void fail(Instant now) { completedAt = now; status = ImportJobStatus.FAILED; }
    public ImportJobStatus getStatus() { return status; }
    public String getSourceCsv() { return sourceCsv; }
    public int getRowsTotal() { return rowsTotal; }
    public int getRowsSucceeded() { return rowsSucceeded; }
    public int getRowsFailed() { return rowsFailed; }
    public Instant getCompletedAt() { return completedAt; }
}
