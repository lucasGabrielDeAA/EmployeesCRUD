package com.technus.employee.batch;

import com.technus.employee.entity.Employee;
import com.technus.employee.repository.EmployeeRepository;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class EmployeeCsvProcessor implements ItemProcessor<EmployeeCsvRow, Employee> {
    private static final Pattern EMAIL_RX = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final EmployeeRepository repository;
    private final Set<String> seenInBatch = ConcurrentHashMap.newKeySet();

    public EmployeeCsvProcessor(EmployeeRepository repository) { this.repository = repository; }

    @Override
    public Employee process(EmployeeCsvRow row) {
        String email = row.email() == null ? "" : row.email().trim().toLowerCase();
        if (!EMAIL_RX.matcher(email).matches()) {
            throw new InvalidEmployeeCsvException("Invalid email: " + email);
        }
        if (!seenInBatch.add(email) || repository.existsByEmailIgnoreCase(email)) {
            return null; // filtrado (duplicado) sem abortar o step
        }
        return new Employee(null, row.firstName().trim(), row.lastName().trim(), email);
    }
}