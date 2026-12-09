package com.technus.employee.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmployeeRequest(
        @NotBlank(message = "firstName é obrigatório") String firstName,
        @NotBlank(message = "lastName é obrigatório") String lastName,
        @NotBlank(message = "email é obrigatório") @Email(message = "email inválido") String email
) {}