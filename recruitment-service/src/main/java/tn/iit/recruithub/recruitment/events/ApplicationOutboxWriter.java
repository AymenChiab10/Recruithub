package tn.iit.recruithub.recruitment.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ApplicationOutboxWriter {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public ApplicationOutboxWriter(OutboxEventRepository repository, ObjectMapper objectMapper) {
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
