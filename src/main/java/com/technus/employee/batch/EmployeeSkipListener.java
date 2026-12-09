package com.technus.employee.batch;

import com.technus.employee.document.EmployeeAuditLog;
import com.technus.employee.entity.Employee;
import com.technus.employee.repository.EmployeeAuditRepository;
import java.time.Instant;
import org.springframework.batch.core.listener.SkipListener;
import org.springframework.stereotype.Component;

@Component
public class EmployeeSkipListener implements SkipListener<EmployeeCsvRow, Employee> {

    private final EmployeeAuditRepository auditRepository;

    public EmployeeSkipListener(EmployeeAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Override
    public void onSkipInRead(Throwable t) {
        auditRepository.save(new EmployeeAuditLog(null, "BATCH_SKIP", null, "READ -> " + t.getMessage(), Instant.now()));
    }

    @Override
    public void onSkipInProcess(EmployeeCsvRow item, Throwable t) {
        auditRepository.save(new EmployeeAuditLog(null, "BATCH_SKIP", null, item + " -> " + t.getMessage(), Instant.now()));
    }
}
