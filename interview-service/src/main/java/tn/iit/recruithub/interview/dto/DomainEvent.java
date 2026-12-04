package tn.iit.recruithub.interview.dto;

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
