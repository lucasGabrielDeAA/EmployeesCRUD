package com.technus.employee.batch;

public class InvalidEmployeeCsvException extends RuntimeException {
    public InvalidEmployeeCsvException(String message) {
        super(message);
    }
}
