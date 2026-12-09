package com.technus.employee.messaging;

import static org.mockito.Mockito.verify;

import com.technus.employee.event.EmployeeCreatedEvent;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

@ExtendWith(MockitoExtension.class)
class EmployeeEventPublisherTest {

    @Mock
    private KafkaTemplate<String, EmployeeCreatedEvent> kafkaTemplate;

    @InjectMocks
    private EmployeeEventPublisher publisher;

    @Test
    void shouldPublishEventToEmployeeCreatedTopic() {
        EmployeeCreatedEvent event = new EmployeeCreatedEvent(
                UUID.randomUUID(), 42L, "Ana Silva", "ana@company.com", Instant.now());

        publisher.onEmployeeCreated(event);

        verify(kafkaTemplate).send(EmployeeEventPublisher.TOPIC, "42", event);
    }
}
