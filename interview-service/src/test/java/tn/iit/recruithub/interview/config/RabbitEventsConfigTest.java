package tn.iit.recruithub.interview.config;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import tn.iit.recruithub.interview.dto.DomainEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitEventsConfigTest {
    @Test
    void convertsInterviewEventsToJsonForNotificationService() {
        DomainEvent event = new DomainEvent("event-1", "interview.created", Instant.parse("2026-12-03T00:00:00Z"),
                17L, 4L, "candidate@example.test", "Entretien planifié", "Un entretien a été planifié.");
        MessageConverter converter = new RabbitEventsConfig().rabbitMessageConverter();

        var message = converter.toMessage(event, new MessageProperties());
        var decoded = (DomainEvent) converter.fromMessage(message);

        assertEquals(event, decoded);
    }
}
