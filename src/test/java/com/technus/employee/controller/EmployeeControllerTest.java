package com.technus.employee.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.technus.employee.config.SecurityConfig;
import com.technus.employee.dto.EmployeeRequest;
import com.technus.employee.dto.EmployeeResponse;
import com.technus.employee.exception.DuplicateEmailException;
import com.technus.employee.exception.EmployeeNotFoundException;
import com.technus.employee.exception.GlobalExceptionHandler;
import com.technus.employee.security.JwtAuthenticationFilter;
import com.technus.employee.security.JwtService;
import com.technus.employee.service.EmployeeService;
import io.jsonwebtoken.MalformedJwtException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EmployeeController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class EmployeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService service;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void getEmployeesWithoutAuthShouldBeRejected() throws Exception {
        mockMvc.perform(get("/employees"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(roles = "USER")
    void getEmployeesAsUserShouldReturn200() throws Exception {
        when(service.findAll()).thenReturn(List.of(new EmployeeResponse(1L, "Ana", "Silva", "ana@company.com")));

        mockMvc.perform(get("/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].email").value("ana@company.com"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void getEmployeeNotFoundShouldReturn404ProblemDetail() throws Exception {
        when(service.findById(999L)).thenThrow(new EmployeeNotFoundException(999L));

        mockMvc.perform(get("/employees/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Employee not found: 999"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void postEmployeeAsUserShouldReturn403() throws Exception {
        mockMvc.perform(post("/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Silva\",\"email\":\"ana@company.com\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void postEmployeeAsAdminShouldReturn201WithLocation() throws Exception {
        when(service.create(any(EmployeeRequest.class)))
                .thenReturn(new EmployeeResponse(4L, "Ana", "Silva", "ana@company.com"));

        mockMvc.perform(post("/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Silva\",\"email\":\"ana@company.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/employees/4")))
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void postEmployeeWithInvalidPayloadShouldReturn400() throws Exception {
        mockMvc.perform(post("/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"lastName\":\"Silva\",\"email\":\"invalido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void postEmployeeWithDuplicateEmailShouldReturn409() throws Exception {
        when(service.create(any(EmployeeRequest.class)))
                .thenThrow(new DuplicateEmailException("ana@company.com"));

        mockMvc.perform(post("/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Silva\",\"email\":\"ana@company.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email already registered: ana@company.com"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void putEmployeeAsAdminShouldReturn200() throws Exception {
        when(service.update(eq(1L), any(EmployeeRequest.class)))
                .thenReturn(new EmployeeResponse(1L, "Ana", "Souza", "ana.souza@company.com"));

        mockMvc.perform(put("/employees/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Souza\",\"email\":\"ana.souza@company.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Souza"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteEmployeeAsAdminShouldReturn204() throws Exception {
        doNothing().when(service).delete(1L);

        mockMvc.perform(delete("/employees/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void validBearerTokenShouldAuthenticateThroughJwtFilter() throws Exception {
        UserDetails user = new User("viewer", "pw", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(jwtService.extractUsername("valid-token")).thenReturn("viewer");
        when(userDetailsService.loadUserByUsername("viewer")).thenReturn(user);
        when(jwtService.isValid("valid-token", user)).thenReturn(true);
        when(service.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/employees").header(HttpHeaders.AUTHORIZATION, "Bearer valid-token"))
                .andExpect(status().isOk());
    }

    @Test
    void invalidBearerTokenShouldFailAuthenticationGracefully() throws Exception {
        when(jwtService.extractUsername("bad-token")).thenThrow(new MalformedJwtException("invalid"));

        mockMvc.perform(get("/employees").header(HttpHeaders.AUTHORIZATION, "Bearer bad-token"))
                .andExpect(status().is4xxClientError());
    }
}
