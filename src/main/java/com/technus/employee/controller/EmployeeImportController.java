package com.technus.employee.controller;

import com.technus.employee.dto.BatchImportResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/employees/import")
public class EmployeeImportController {

    private final JobOperator jobOperator;
    private final Job importEmployeesJob;

    public EmployeeImportController(JobOperator jobOperator, Job importEmployeesJob) {
        this.jobOperator = jobOperator;
        this.importEmployeesJob = importEmployeesJob;
    }

    @PostMapping(consumes = {MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.ALL_VALUE})
    public ResponseEntity<BatchImportResponse> importEmployees(
            @RequestParam(value = "file", required = false) MultipartFile file) {
        Path tempFile = null;
        try {
            JobParametersBuilder paramsBuilder = new JobParametersBuilder()
                    .addLong("requestedAt", System.currentTimeMillis());

            if (file != null && !file.isEmpty()) {
                tempFile = Files.createTempFile("employees-import-", ".csv");
                file.transferTo(tempFile);
                paramsBuilder.addString("filePath", tempFile.toAbsolutePath().toString());
            }

            JobParameters params = paramsBuilder.toJobParameters();
            JobExecution execution = jobOperator.start(importEmployeesJob, params);

            long readCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getReadCount).sum();
            long writeCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getWriteCount).sum();
            long skipCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getSkipCount).sum();

            BatchImportResponse response = new BatchImportResponse(
                    execution.getId(),
                    execution.getStatus().name(),
                    readCount,
                    writeCount,
                    skipCount);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Batch import failed: " + ex.getMessage(), ex);
        } finally {
            if (tempFile != null) {
                try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
            }
        }
    }
}
