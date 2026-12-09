package com.technus.employee.batch;

import static org.assertj.core.api.Assertions.assertThat;

import com.technus.employee.TestcontainersConfiguration;
import com.technus.employee.document.EmployeeAuditLog;
import com.technus.employee.repository.EmployeeAuditRepository;
import com.technus.employee.repository.EmployeeRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class EmployeeImportJobTest {

    @Autowired
    private JobOperator jobOperator;

    @Autowired
    private Job importEmployeesJob;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private EmployeeAuditRepository auditRepository;

    @BeforeEach
    void cleanAudit() {
        auditRepository.deleteAll();
    }

    @Test
    void importEmployeesJobShouldPersistValidRowsFilterDuplicatesAndAuditSkips() throws Exception {
        long countBefore = employeeRepository.count();
        JobParameters params = new JobParametersBuilder()
                .addLong("requestedAt", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobOperator.start(importEmployeesJob, params);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(employeeRepository.count()).isEqualTo(countBefore + 3);
        assertThat(employeeRepository.existsByEmailIgnoreCase("carlos.mendes@company.com")).isTrue();
        assertThat(employeeRepository.existsByEmailIgnoreCase("fernanda.lima@company.com")).isTrue();
        assertThat(employeeRepository.existsByEmailIgnoreCase("lucas.rocha@company.com")).isTrue();

        List<EmployeeAuditLog> skips = auditRepository.findAll().stream()
                .filter(log -> "BATCH_SKIP".equals(log.action()))
                .toList();
        assertThat(skips).hasSize(1);
        assertThat(skips.get(0).details()).contains("email-invalido");
    }
}
