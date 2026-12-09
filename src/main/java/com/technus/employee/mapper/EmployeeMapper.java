package com.technus.employee.mapper;

import com.technus.employee.dto.EmployeeRequest;
import com.technus.employee.dto.EmployeeResponse;
import com.technus.employee.entity.Employee;

import org.springframework.stereotype.Component;

@Component
public class EmployeeMapper {
    public Employee toEntity(EmployeeRequest req) {
        return new Employee(null, req.firstName().trim(), req.lastName().trim(), req.email().trim().toLowerCase());
    }

    public EmployeeResponse toResponse(Employee entity) {
        return new EmployeeResponse(entity.getId(), entity.getFirstName(), entity.getLastName(), entity.getEmail());
    }
}