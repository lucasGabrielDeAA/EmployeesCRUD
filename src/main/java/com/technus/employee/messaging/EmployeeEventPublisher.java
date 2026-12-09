package com.technus.employee.messaging;

import com.technus.employee.event.EmployeeCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmployeeEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EmployeeEventPublisher.class);
    public static final String TOPIC = "employee.created";
    private final KafkaTemplate<String, EmployeeCreatedEvent> kafkaTemplate;

    public EmployeeEventPublisher(KafkaTemplate<String, EmployeeCreatedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmployeeCreated(EmployeeCreatedEvent event) {
        var future = kafkaTemplate.send(TOPIC, String.valueOf(event.employeeId()), event);
        if (future != null) {
            future.whenComplete((res, ex) -> {
                if (ex != null) {
                    log.error("Failed to publish {} to {}: {}", event.eventId(), TOPIC, ex.getMessage(), ex);
                } else {
                    log.info("Published {} to {} [partition={}, offset={}]",
                            event.eventId(), TOPIC, res.getRecordMetadata().partition(), res.getRecordMetadata().offset());
                }
            });
        }
    }
}
