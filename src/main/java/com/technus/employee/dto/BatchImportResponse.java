package com.technus.employee.dto;

public record BatchImportResponse(
        long jobExecutionId,
        String status,
        long readCount,
        long writeCount,
        long skipCount
) {}
