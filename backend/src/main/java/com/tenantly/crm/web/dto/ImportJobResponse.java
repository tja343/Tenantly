package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.AccountImportJob;
import com.tenantly.crm.domain.ImportRowError;
import com.tenantly.crm.domain.ImportJobStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ImportJobResponse(UUID id, ImportJobStatus status, int rowsTotal, int rowsSucceeded,
    int rowsFailed, Instant createdAt, Instant completedAt, List<RowError> errors) {
    public static ImportJobResponse from(AccountImportJob job, List<ImportRowError> errors) {
        return new ImportJobResponse(job.getId(), job.getStatus(), job.getRowsTotal(), job.getRowsSucceeded(),
            job.getRowsFailed(), job.getCreatedAt(), job.getCompletedAt(), errors.stream().map(RowError::from).toList());
    }

    public record RowError(int rowNumber, String code, String message) {
        static RowError from(ImportRowError error) {
            return new RowError(error.getRowNumber(), error.getErrorCode(), error.getErrorMessage());
        }
    }
}
