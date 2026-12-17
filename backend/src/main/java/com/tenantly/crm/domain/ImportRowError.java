package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "import_row_errors")
public class ImportRowError extends TenantScopedEntity {
    @Column(name = "import_job_id", nullable = false)
    private UUID importJobId;
    @Column(name = "row_number", nullable = false)
    private int rowNumber;
    @Column(name = "error_code", nullable = false, length = 48)
    private String errorCode;
    @Column(name = "error_message", nullable = false, length = 500)
    private String errorMessage;

    protected ImportRowError() { }

    public ImportRowError(UUID id, UUID tenantId, UUID ownerId, UUID createdBy, UUID importJobId,
        int rowNumber, String errorCode, String errorMessage) {
        super(id, tenantId, ownerId, createdBy);
        this.importJobId = importJobId; this.rowNumber = rowNumber; this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }
    public UUID getImportJobId() { return importJobId; }
    public int getRowNumber() { return rowNumber; }
    public String getErrorCode() { return errorCode; }
    public String getErrorMessage() { return errorMessage; }
}
