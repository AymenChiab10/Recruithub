package tn.iit.recruithub.notification.service;

import java.time.Instant;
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
        message.setSubject(event.subject() == null ? "RecruitHub notification" : event.subject());
        message.setText("%s\n\nType: %s\nCandidature: %s\nEntretien: %s\nÉvénement: %s"
                .formatted(event.message() == null ? "" : event.message(),
                        event.eventType(), event.applicationId(), event.interviewId(), event.eventId()));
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
    }
}
