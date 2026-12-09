package com.technus.employee.dao;

import org.springframework.stereotype.Repository;

import com.technus.employee.entity.Employee;
import com.technus.employee.model.Employees;

// Marks this class as a Spring-managed repository component
@Repository
public class EmployeeDAO {

    // Stores employee data in memory
    private final Employees employees = new Employees();

    // Constructor used to add initial employee data
    public EmployeeDAO() {

        // Adds the first employee
        employees.getEmployeeList()
                .add(new Employee(Long.valueOf(1), "Juca", "Silva", "juca_silva@gmail.com"));

        // Adds the second employee
        employees.getEmployeeList()
                .add(new Employee(Long.valueOf(2), "Abelardo", "Barbosa", "abelardob@gmail.com"));

        // Adds the third employee
        employees.getEmployeeList()
                .add(new Employee(Long.valueOf(3), "Joselito", "Sem Noção", "joselito_sn@gmail.com"));
    }

    // Returns all employees
    public Employees getAllEmployees() {
        return employees;
    }

    // Finds an employee using the employee ID
    public Employee getEmployeeById(Long id) {

        // Searches the employee list for the specified ID
        return employees.getEmployeeList()
                .stream()
                .filter(employee -> employee.getId().equals(id))
                .findFirst()
                .orElse(null);
    }

    // Adds a new employee to the list
    public void addEmployee(Employee employee) {
        employees.getEmployeeList().add(employee);
    }
}