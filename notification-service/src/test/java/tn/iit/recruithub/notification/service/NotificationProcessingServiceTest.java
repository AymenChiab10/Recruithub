package tn.iit.recruithub.notification.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import tn.iit.recruithub.notification.dto.DomainEvent;
import tn.iit.recruithub.notification.persistence.ProcessedEvent;
import tn.iit.recruithub.notification.persistence.ProcessedEventRepository;

@ExtendWith(MockitoExtension.class)
class NotificationProcessingServiceTest {
    @Mock
    private ProcessedEventRepository processedEvents;
    @Mock
    private JavaMailSender mailSender;

    private NotificationProcessingService service;

    @BeforeEach
    void setUp() {
        service = new NotificationProcessingService(processedEvents, mailSender, "from@example.test");
    }

    @Test
    void duplicateEventDoesNotSendAnotherEmail() {
        DomainEvent event = event();
        when(processedEvents.existsById(event.eventId())).thenReturn(true);

        service.process(event);

        verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
        verify(processedEvents, never()).saveAndFlush(org.mockito.ArgumentMatchers.any(ProcessedEvent.class));
    }

    @Test
    void invalidEventIsRejectedWithoutRetryingOrSending() {
        DomainEvent event = new DomainEvent(UUID.randomUUID(), "application.created",
                Instant.now(), 1L, null, "", "subject", "message");

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> service.process(event));

        verify(mailSender, never()).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
        verify(processedEvents, never()).saveAndFlush(org.mockito.ArgumentMatchers.any(ProcessedEvent.class));
    }

    @Test
    void smtpFailureCanBeRetriedWithoutMarkingEventAsProcessed() {
        DomainEvent event = event();
        when(processedEvents.existsById(event.eventId())).thenReturn(false, false);
        doThrow(new MailSendException("SMTP unavailable")).doNothing()
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        assertThrows(MailSendException.class, () -> service.process(event));
        service.process(event);

        verify(processedEvents, org.mockito.Mockito.times(2))
                .saveAndFlush(org.mockito.ArgumentMatchers.any(ProcessedEvent.class));
        verify(mailSender, org.mockito.Mockito.times(2))
                .send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @ParameterizedTest
    @CsvSource({"ACCEPTED, acceptée, 'Votre candidature a été acceptée'",
            "REJECTED, refusée, 'Mise à jour de votre candidature'"})
    void sendsFrenchDecisionEmailAndIncludesRecruiterComment(
            String decision, String expectedOutcome, String expectedSubject) {
        Instant decidedAt = Instant.parse("2026-12-04T10:15:00Z");
        DomainEvent event = new DomainEvent(UUID.randomUUID(), "ApplicationDecided", decidedAt,
                42L, null, "candidate@example.test", null, null,
                84L, 21L, decision, "Merci pour votre candidature.", "recruiter-subject", decidedAt);
        when(processedEvents.existsById(event.eventId())).thenReturn(false);

        service.process(event);

        org.mockito.ArgumentCaptor<SimpleMailMessage> mail =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertEquals(expectedSubject, mail.getValue().getSubject());
        assertTrue(mail.getValue().getText().contains("candidature n° 42 pour l'offre n° 84 a été "
                + expectedOutcome));
        assertTrue(mail.getValue().getText().contains("Commentaire du recruteur :\nMerci pour votre candidature."));
        assertTrue(mail.getValue().getText().contains("4 décembre 2026 à 11:15"));
        verify(processedEvents).saveAndFlush(org.mockito.ArgumentMatchers.any(ProcessedEvent.class));
    }

    private DomainEvent event() {
        return new DomainEvent(UUID.randomUUID(), "application.created", Instant.now(),
                1L, null, "candidate@example.test", "subject", "message");
    }
}
