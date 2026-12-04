package tn.iit.recruithub.recruitment.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class ApplicationOutboxPublisherTest {
    @Test
    void retainsEventsWhenRabbitIsUnavailableAndMarksPublishedAfterConfirmation() {
        OutboxEventRepository repository = org.mockito.Mockito.mock(OutboxEventRepository.class);
        RabbitTemplate rabbitTemplate = org.mockito.Mockito.mock(RabbitTemplate.class);
        OutboxEvent event = event();
        when(repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of(event));
        doThrow(new AmqpException("broker unavailable")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));
        ApplicationOutboxPublisher publisher = new ApplicationOutboxPublisher(repository, rabbitTemplate, "events", 20);

        publisher.publishPending();

        assertEquals(1, event.getAttempts());
        assertNull(event.getPublishedAt());

        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(), anyString(), any(Object.class), any(CorrelationData.class));
        publisher.publishPending();

        assertEquals(2, event.getAttempts());
        assertNotNull(event.getPublishedAt());
    }

    private OutboxEvent event() {
        OutboxEvent event = new OutboxEvent();
        event.setEventId(UUID.randomUUID());
        event.setType("application.created");
        event.setAggregateId("12");
        event.setPayload(new ObjectMapper().createObjectNode().put("eventType", "application.created"));
        return event;
    }
}
