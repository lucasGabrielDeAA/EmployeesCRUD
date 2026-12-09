package com.technus.employee.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.technus.employee.document.EmployeeAuditLog;
import com.technus.employee.dto.EmployeeRequest;
import com.technus.employee.dto.EmployeeResponse;
import com.technus.employee.entity.Employee;
import com.technus.employee.event.EmployeeCreatedEvent;
import com.technus.employee.exception.DuplicateEmailException;
import com.technus.employee.exception.EmployeeNotFoundException;
import com.technus.employee.mapper.EmployeeMapper;
import com.technus.employee.repository.EmployeeAuditRepository;
import com.technus.employee.repository.EmployeeRepository;
import com.technus.employee.service.impl.EmployeeServiceImpl;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    @Mock
    private EmployeeRepository repository;

    @Mock
    private EmployeeAuditRepository auditRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private EmployeeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EmployeeServiceImpl(repository, auditRepository, new EmployeeMapper(), eventPublisher);
    }

    @Test
    void findAllShouldReturnMappedResponses() {
        when(repository.findAll()).thenReturn(List.of(
                new Employee(1L, "Ana", "Silva", "ana@company.com"),
                new Employee(2L, "Bruno", "Costa", "bruno@company.com")
        ));

        List<EmployeeResponse> result = service.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).isEqualTo(new EmployeeResponse(1L, "Ana", "Silva", "ana@company.com"));
    }

    @Test
    void findByIdShouldReturnEmployeeWhenExists() {
        when(repository.findById(1L)).thenReturn(Optional.of(new Employee(1L, "Ana", "Silva", "ana@company.com")));

        EmployeeResponse result = service.findById(1L);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.email()).isEqualTo("ana@company.com");
    }

    @Test
    void findByIdShouldThrowWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(EmployeeNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void createShouldSaveNormalizedEmployeeAndWriteAuditLog() {
        EmployeeRequest request = new EmployeeRequest(" Ana ", " Silva ", " ANA@Company.com ");
        when(repository.existsByEmailIgnoreCase("ana@company.com")).thenReturn(false);
        when(repository.save(any(Employee.class)))
                .thenReturn(new Employee(10L, "Ana", "Silva", "ana@company.com"));

        EmployeeResponse response = service.create(request);

        assertThat(response).isEqualTo(new EmployeeResponse(10L, "Ana", "Silva", "ana@company.com"));
        ArgumentCaptor<EmployeeAuditLog> auditCaptor = ArgumentCaptor.forClass(EmployeeAuditLog.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("CREATE");
        assertThat(auditCaptor.getValue().employeeId()).isEqualTo(10L);
        verify(eventPublisher).publishEvent(any(EmployeeCreatedEvent.class));
    }

    @Test
    void createShouldRejectDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase("ana@company.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new EmployeeRequest("Ana", "Silva", "ana@company.com")))
                .isInstanceOf(DuplicateEmailException.class);

        verify(repository, never()).save(any());
        verify(auditRepository, never()).save(any());
    }

    @Test
    void updateShouldModifyFieldsAndWriteAuditLog() {
        Employee existing = new Employee(1L, "Ana", "Silva", "ana@company.com");
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsByEmailIgnoreCase("ana.souza@company.com")).thenReturn(false);
        when(repository.save(existing)).thenReturn(existing);

        EmployeeResponse updated = service.update(1L, new EmployeeRequest("Ana", "Souza", "ana.souza@company.com"));

        assertThat(updated.lastName()).isEqualTo("Souza");
        assertThat(updated.email()).isEqualTo("ana.souza@company.com");
        ArgumentCaptor<EmployeeAuditLog> auditCaptor = ArgumentCaptor.forClass(EmployeeAuditLog.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("UPDATE");
    }

    @Test
    void updateShouldAllowKeepingSameEmail() {
        Employee existing = new Employee(1L, "Ana", "Silva", "ana@company.com");
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        EmployeeResponse updated = service.update(1L, new EmployeeRequest("Ana", "Maria", "ANA@company.com"));

        assertThat(updated.lastName()).isEqualTo("Maria");
        verify(repository, never()).existsByEmailIgnoreCase(any());
    }

    @Test
    void updateShouldRejectDuplicateEmailFromAnotherEmployee() {
        Employee existing = new Employee(1L, "Ana", "Silva", "ana@company.com");
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsByEmailIgnoreCase("other@company.com")).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, new EmployeeRequest("Ana", "Silva", "other@company.com")))
                .isInstanceOf(DuplicateEmailException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateShouldThrowWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, new EmployeeRequest("Ana", "Silva", "ana@company.com")))
                .isInstanceOf(EmployeeNotFoundException.class);
    }

    @Test
    void deleteShouldRemoveEmployeeAndWriteAuditLog() {
        Employee existing = new Employee(1L, "Ana", "Silva", "ana@company.com");
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        service.delete(1L);

        verify(repository).deleteById(1L);
        ArgumentCaptor<EmployeeAuditLog> auditCaptor = ArgumentCaptor.forClass(EmployeeAuditLog.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("DELETE");
        assertThat(auditCaptor.getValue().employeeId()).isEqualTo(1L);
    }

    @Test
    void deleteShouldThrowWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(EmployeeNotFoundException.class);

        verify(repository, never()).deleteById(any());
        verify(auditRepository, never()).save(any());
    }
}
