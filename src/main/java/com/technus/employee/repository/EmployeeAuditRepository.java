package com.technus.employee.repository;

import com.technus.employee.document.EmployeeAuditLog;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EmployeeAuditRepository extends MongoRepository<EmployeeAuditLog, String> {}