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
        String message,
        Long offerId,
        Long candidateId,
        String decision,
        String decisionComment,
        String decidedBy,
        Instant decidedAt
) {
    public DomainEvent(UUID eventId, String eventType, Instant occurredAt,
                       Long applicationId, Long interviewId, String recipientEmail,
                       String subject, String message) {
        this(eventId, eventType, occurredAt, applicationId, interviewId, recipientEmail,
                subject, message, null, null, null, null, null, null);
    }
}
