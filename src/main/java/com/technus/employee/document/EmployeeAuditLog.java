package com.technus.employee.document;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("employee_audit_logs")
public record EmployeeAuditLog(
        @Id String id,
        String action,       // CREATE | UPDATE | DELETE | BATCH_SKIP
        Long employeeId,
        String details,
        Instant timestamp
) {}