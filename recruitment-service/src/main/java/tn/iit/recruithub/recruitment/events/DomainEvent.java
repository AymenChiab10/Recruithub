package tn.iit.recruithub.recruitment.events;

import java.time.Instant;

public record DomainEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long applicationId,
        Long interviewId,
        String recipientEmail,
        String subject,
        String message
) { }
