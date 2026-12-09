package com.technus.employee.event;

import java.time.Instant;
import java.util.UUID;

public record EmployeeCreatedEvent(
        UUID eventId,
        Long employeeId,
        String fullName,
        String email,
        Instant occurredAt
) {}
