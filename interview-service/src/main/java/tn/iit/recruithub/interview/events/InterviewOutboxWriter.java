package tn.iit.recruithub.interview.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.iit.recruithub.interview.dto.DomainEvent;

@Component
public class InterviewOutboxWriter {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public InterviewOutboxWriter(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void enqueue(DomainEvent event, String aggregateId) {
        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventId(UUID.fromString(event.eventId()));
        outboxEvent.setType(event.eventType());
        outboxEvent.setAggregateId(aggregateId);
        outboxEvent.setPayload(objectMapper.valueToTree(event));
        repository.save(outboxEvent);
    }
}
