package tn.iit.recruithub.recruitment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import tn.iit.recruithub.recruitment.dto.DecisionRequest;
import tn.iit.recruithub.recruitment.events.ApplicationOutboxWriter;
import tn.iit.recruithub.recruitment.events.DomainEvent;
import tn.iit.recruithub.recruitment.exception.ConflictException;
import tn.iit.recruithub.recruitment.integration.ResilientRemoteClients;
import tn.iit.recruithub.recruitment.model.Candidate;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.model.Offer;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;
import tn.iit.recruithub.recruitment.repository.CandidateRepository;
import tn.iit.recruithub.recruitment.repository.OfferRepository;

class ApplicationDecisionServiceTest {
    @ParameterizedTest
    @EnumSource(DecisionRequest.Decision.class)
    void recordsFinalDecisionAndEnqueuesItsEvent(DecisionRequest.Decision decision) {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationOutboxWriter outbox = mock(ApplicationOutboxWriter.class);
        JobApplication application = eligibleApplication();
        when(applications.findByIdForDecision(42L)).thenReturn(Optional.of(application));
        when(applications.save(application)).thenReturn(application);
        RecruitmentService service = service(applications, outbox);

        var response = service.decideApplication(42L, new DecisionRequest(decision, "  Très bon profil.  "),
                "recruiter-subject");

        assertEquals(decision.name(), response.status());
        assertEquals("recruiter-subject", response.decidedBy());
        assertEquals("Très bon profil.", response.decisionComment());
        assertNotNull(response.decidedAt());
        assertEquals(decision.name(), application.getStatus().name());
        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(outbox).enqueue(eventCaptor.capture(), eq("42"));
        DomainEvent event = eventCaptor.getValue();
        assertEquals("ApplicationDecided", event.eventType());
        assertEquals(42L, event.applicationId());
        assertEquals(84L, event.offerId());
        assertEquals(21L, event.candidateId());
        assertEquals(decision.name(), event.decision());
        assertEquals("Très bon profil.", event.decisionComment());
        assertEquals("recruiter-subject", event.decidedBy());
        assertEquals(response.decidedAt(), event.decidedAt());
    }

    @ParameterizedTest
    @EnumSource(value = JobApplication.ApplicationStatus.class,
            names = {"RECEIVED", "DIPLOMA_PENDING_VERIFICATION", "SCORING_PENDING", "SCORED", "DIPLOMA_NOT_FOUND"})
    void refusesApplicationsThatAreNotReadyForDecision(JobApplication.ApplicationStatus status) {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationOutboxWriter outbox = mock(ApplicationOutboxWriter.class);
        JobApplication application = eligibleApplication();
        application.setStatus(status);
        if (status == JobApplication.ApplicationStatus.SCORED
                || status == JobApplication.ApplicationStatus.DIPLOMA_NOT_FOUND) {
            application.setScoringCompleted(false);
        }
        when(applications.findByIdForDecision(42L)).thenReturn(Optional.of(application));

        assertThrows(ConflictException.class, () -> service(applications, outbox).decideApplication(
                42L, new DecisionRequest(DecisionRequest.Decision.ACCEPTED, null), "recruiter-subject"));
        verify(outbox, never()).enqueue(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
    }

    @ParameterizedTest
    @EnumSource(value = JobApplication.ApplicationStatus.class, names = {"ACCEPTED", "REJECTED"})
    void decidedApplicationsAreImmutable(JobApplication.ApplicationStatus status) {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationOutboxWriter outbox = mock(ApplicationOutboxWriter.class);
        JobApplication application = eligibleApplication();
        application.setStatus(status);
        when(applications.findByIdForDecision(42L)).thenReturn(Optional.of(application));

        ConflictException conflict = assertThrows(ConflictException.class,
                () -> service(applications, outbox).decideApplication(
                        42L, new DecisionRequest(DecisionRequest.Decision.REJECTED, null), "recruiter-subject"));

        assertEquals("This application has already been decided", conflict.getMessage());
        verify(outbox, never()).enqueue(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
    }

    private RecruitmentService service(ApplicationRepository applications, ApplicationOutboxWriter outbox) {
        return new RecruitmentService(
                mock(CandidateRepository.class),
                mock(OfferRepository.class),
                applications,
                mock(ApplicationProcessingService.class),
                mock(ResilientRemoteClients.class),
                outbox);
    }

    private JobApplication eligibleApplication() {
        Candidate candidate = new Candidate();
        candidate.setId(21L);
        candidate.setEmail("candidate@example.test");
        Offer offer = new Offer();
        offer.setId(84L);
        offer.setTitle("Développeur Java");
        JobApplication application = new JobApplication();
        application.setId(42L);
        application.setCandidate(candidate);
        application.setOffer(offer);
        application.setStatus(JobApplication.ApplicationStatus.SCORED);
        application.setScoringCompleted(true);
        application.setSubmittedAt(Instant.EPOCH);
        return application;
    }
}
