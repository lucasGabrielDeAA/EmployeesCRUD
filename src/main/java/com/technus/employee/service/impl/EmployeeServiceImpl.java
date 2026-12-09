package com.technus.employee.service.impl;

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
import com.technus.employee.service.EmployeeService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository repository;
    private final EmployeeAuditRepository auditRepository;
    private final EmployeeMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    public EmployeeServiceImpl(
            EmployeeRepository repository,
            EmployeeAuditRepository auditRepository,
            EmployeeMapper mapper,
            ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    @Override
    public List<EmployeeResponse> findAll() {
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @Override
    public EmployeeResponse findById(Long id) {
        return repository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new EmployeeNotFoundException(id));
    }

    @Transactional
    @Override
    public EmployeeResponse create(EmployeeRequest request) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCase(email)) throw new DuplicateEmailException(email);
        Employee saved = repository.save(mapper.toEntity(request));
        Instant now = Instant.now();
        auditRepository.save(new EmployeeAuditLog(null, "CREATE", saved.getId(), saved.getEmail(), now));
        eventPublisher.publishEvent(new EmployeeCreatedEvent(
                UUID.randomUUID(),
                saved.getId(),
                saved.getFirstName() + " " + saved.getLastName(),
                saved.getEmail(),
                now));
        return mapper.toResponse(saved);
    }

    @Transactional
    @Override
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee existing = repository.findById(id).orElseThrow(() -> new EmployeeNotFoundException(id));
        String normalizedEmail = request.email().trim().toLowerCase();
        if (!existing.getEmail().equalsIgnoreCase(normalizedEmail) && repository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException(normalizedEmail);
        }
        existing.setFirstName(request.firstName().trim());
        existing.setLastName(request.lastName().trim());
        existing.setEmail(normalizedEmail);
        Employee updated = repository.save(existing);
        auditRepository.save(new EmployeeAuditLog(null, "UPDATE", updated.getId(), updated.getEmail(), Instant.now()));
        return mapper.toResponse(updated);
    }

    @Transactional
    @Override
    public void delete(Long id) {
        Employee existing = repository.findById(id).orElseThrow(() -> new EmployeeNotFoundException(id));
        repository.deleteById(id);
        auditRepository.save(new EmployeeAuditLog(null, "DELETE", id, existing.getEmail(), Instant.now()));
    }
}