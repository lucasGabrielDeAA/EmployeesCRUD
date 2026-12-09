package com.technus.employee.batch;

import com.technus.employee.entity.Employee;
import com.technus.employee.repository.EmployeeRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class EmployeeImportJobConfig {

    @Bean
    @StepScope
    public FlatFileItemReader<EmployeeCsvRow> employeeCsvReader(
            @Value("#{jobParameters['filePath']}") String filePath) {
        Resource resource = (filePath != null && !filePath.isBlank())
                ? new FileSystemResource(filePath)
                : new ClassPathResource("data/employees.csv");

        return new FlatFileItemReaderBuilder<EmployeeCsvRow>()
                .name("employeeCsvReader")
                .resource(resource)
                .linesToSkip(1)
                .delimited()
                .names("firstName", "lastName", "email")
                .fieldSetMapper(fs -> new EmployeeCsvRow(
                        fs.readString("firstName"),
                        fs.readString("lastName"),
                        fs.readString("email")))
                .build();
    }

    @Bean
    public ItemWriter<Employee> employeeItemWriter(EmployeeRepository employeeRepository) {
        return chunk -> employeeRepository.saveAll(chunk.getItems());
    }

    @Bean
    public Step importEmployeesStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            FlatFileItemReader<EmployeeCsvRow> reader,
            EmployeeCsvProcessor processor,
            ItemWriter<Employee> writer,
            EmployeeSkipListener skipListener) {
        return new StepBuilder("importEmployeesStep", jobRepository)
                .<EmployeeCsvRow, Employee>chunk(10)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .faultTolerant()
                .skip(InvalidEmployeeCsvException.class)
                .skip(FlatFileParseException.class)
                .skipLimit(50)
                .listener(skipListener)
                .build();
    }

    @Bean
    public Job importEmployeesJob(JobRepository jobRepository, Step importEmployeesStep) {
        return new JobBuilder("importEmployeesJob", jobRepository)
                .start(importEmployeesStep)
                .build();
    }
}
