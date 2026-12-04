package tn.iit.recruithub.notification.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.iit.recruithub.notification.dto.DomainEvent;
import tn.iit.recruithub.notification.persistence.ProcessedEvent;
import tn.iit.recruithub.notification.persistence.ProcessedEventRepository;

@Service
public class NotificationProcessingService {
    private static final DateTimeFormatter DECISION_DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH)
                    .withZone(ZoneId.of("Europe/Paris"));

    private final ProcessedEventRepository processedEvents;
    private final JavaMailSender mailSender;
    private final String sender;

    public NotificationProcessingService(ProcessedEventRepository processedEvents,
                                         JavaMailSender mailSender,
                                         @Value("${recruithub.mail.from}") String sender) {
        this.processedEvents = processedEvents;
        this.mailSender = mailSender;
        this.sender = sender;
    }

    @Transactional
    public void process(DomainEvent event) {
        validate(event);
        if (processedEvents.existsById(event.eventId())) {
            return;
        }

        processedEvents.saveAndFlush(new ProcessedEvent(event.eventId(), Instant.now()));
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(event.recipientEmail());
        if ("ApplicationDecided".equals(event.eventType())) {
            message.setSubject("ACCEPTED".equals(event.decision())
                    ? "Votre candidature a été acceptée"
                    : "Mise à jour de votre candidature");
            String outcome = "ACCEPTED".equals(event.decision()) ? "acceptée" : "refusée";
            String text = "Bonjour,\n\nVotre candidature n° %d pour l'offre n° %d a été %s.\n"
                    .formatted(event.applicationId(), event.offerId(), outcome);
            text += "Décision prise le %s.\n".formatted(DECISION_DATE_FORMAT.format(event.decidedAt()));
            if (event.decisionComment() != null && !event.decisionComment().isBlank()) {
                text += "\nCommentaire du recruteur :\n%s\n".formatted(event.decisionComment());
            }
            message.setText(text);
        } else {
            message.setSubject(event.subject() == null ? "RecruitHub notification" : event.subject());
            message.setText("%s\n\nType: %s\nCandidature: %s\nEntretien: %s\nÉvénement: %s"
                    .formatted(event.message() == null ? "" : event.message(),
                            event.eventType(), event.applicationId(), event.interviewId(), event.eventId()));
        }
        mailSender.send(message);
    }

    private void validate(DomainEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null
                || event.eventType().isBlank() || event.recipientEmail() == null
                || event.recipientEmail().isBlank()) {
            throw new AmqpRejectAndDontRequeueException("Invalid notification event");
        }
        try {
            new InternetAddress(event.recipientEmail(), true).validate();
        } catch (AddressException exception) {
            throw new AmqpRejectAndDontRequeueException("Invalid notification recipient", exception);
        }
        if ("ApplicationDecided".equals(event.eventType())
                && (event.applicationId() == null || event.offerId() == null || event.candidateId() == null
                || event.decidedAt() == null || event.decidedBy() == null || event.decidedBy().isBlank()
                || !("ACCEPTED".equals(event.decision()) || "REJECTED".equals(event.decision())))) {
            throw new AmqpRejectAndDontRequeueException("Invalid application decision event");
        }
    }
}
