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
        String message,
        Long offerId,
        Long candidateId,
        String decision,
        String decisionComment,
        String decidedBy,
        Instant decidedAt
) {
    public DomainEvent(String eventId, String eventType, Instant occurredAt,
                       Long applicationId, Long interviewId, String recipientEmail,
                       String subject, String message) {
        this(eventId, eventType, occurredAt, applicationId, interviewId, recipientEmail,
                subject, message, null, null, null, null, null, null);
    }
}
