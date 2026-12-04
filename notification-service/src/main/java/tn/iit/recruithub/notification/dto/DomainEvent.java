package tn.iit.recruithub.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record DomainEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        Long applicationId,
        Long interviewId,
        String recipientEmail,
        String subject,
        String message
) { }
