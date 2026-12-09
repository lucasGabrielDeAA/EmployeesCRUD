package com.technus.employee.service;

import com.technus.employee.dto.EmployeeRequest;
import com.technus.employee.dto.EmployeeResponse;
import java.util.List;

public interface EmployeeService {
    List<EmployeeResponse> findAll();
    EmployeeResponse findById(Long id);
    EmployeeResponse create(EmployeeRequest request);
    EmployeeResponse update(Long id, EmployeeRequest request);
    void delete(Long id);
}