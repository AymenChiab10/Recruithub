package tn.iit.recruithub.recruitment.service;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ws.soap.client.SoapFaultClientException;
import tn.iit.recruithub.recruitment.dto.ApplicationResponse;
import tn.iit.recruithub.recruitment.events.ApplicationOutboxWriter;
import tn.iit.recruithub.recruitment.events.DomainEvent;
import tn.iit.recruithub.recruitment.exception.ResourceNotFoundException;
import tn.iit.recruithub.recruitment.integration.RemoteDependencyException;
import tn.iit.recruithub.recruitment.integration.ResilientRemoteClients;
import tn.iit.recruithub.recruitment.integration.soap.VerifyDiplomaRequest;
import tn.iit.recruithub.recruitment.model.Candidate;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;

@Service
public class ApplicationProcessingService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApplicationProcessingService.class);

    private final ApplicationRepository applicationRepository;
    private final ResilientRemoteClients remoteClients;
    private final ApplicationOutboxWriter outboxWriter;

    public ApplicationProcessingService(ApplicationRepository applicationRepository,
                                        ResilientRemoteClients remoteClients,
                                        ApplicationOutboxWriter outboxWriter) {
        this.applicationRepository = applicationRepository;
        this.remoteClients = remoteClients;
        this.outboxWriter = outboxWriter;
    }

    @Transactional
    public ApplicationResponse process(Long applicationId) {
        JobApplication application = applicationRepository.findByIdForProcessing(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        Candidate candidate = application.getCandidate();
        boolean scoringWasCompleted = application.isScoringCompleted();

        if (!application.isDiplomaVerificationCompleted()) {
            if (!hasDiploma(candidate)) {
                application.setDiplomaVerificationCompleted(true);
                application.setDiplomaVerified(false);
            } else {
                try {
                    VerifyDiplomaRequest request = new VerifyDiplomaRequest(
                            candidate.getFirstName() + " " + candidate.getLastName(),
                            candidate.getDiplomaTitle(),
                            candidate.getDiplomaInstitution(),
                            candidate.getDiplomaYear());
                    application.setDiplomaVerified(remoteClients.verifyDiploma(request).isValid());
                    application.setDiplomaVerificationCompleted(true);
                } catch (SoapFaultClientException notFound) {
                    application.setDiplomaVerificationCompleted(true);
                    application.setDiplomaVerified(false);
                } catch (RemoteDependencyException unavailable) {
                    LOGGER.warn("Diploma verification is pending for application {}", applicationId, unavailable);
                }
            }
        }

        if (!application.isScoringCompleted()) {
            try {
                var response = remoteClients.calculateScore(application);
                application.setScore(response.getScore());
                application.setScoringCompleted(true);
            } catch (RemoteDependencyException unavailable) {
                LOGGER.warn("Scoring is pending for application {}", applicationId, unavailable);
            }
        }

        application.setStatus(resolveStatus(application));
        JobApplication saved = applicationRepository.save(application);
        if (!scoringWasCompleted && saved.isScoringCompleted()) {
            outboxWriter.enqueue(new DomainEvent(UUID.randomUUID().toString(), "application.scored",
                    Instant.now(), saved.getId(), null, candidate.getEmail(), "Score de candidature disponible",
                    "Le calcul de votre score de candidature est terminé. Score : " + saved.getScore() + "/100."),
                    saved.getId().toString());
        }
        return new ApplicationResponse(saved.getId(), saved.getCandidate().getId(),
                saved.getOffer().getId(), saved.getStatus().name(), saved.getSubmittedAt(),
                saved.getScore(), saved.isDiplomaVerified(), saved.isScoringCompleted(),
                saved.getDecidedAt(), saved.getDecidedBy(), saved.getDecisionComment());
    }

    private boolean hasDiploma(Candidate candidate) {
        return candidate.getDiplomaTitle() != null && !candidate.getDiplomaTitle().isBlank()
                && candidate.getDiplomaInstitution() != null && !candidate.getDiplomaInstitution().isBlank()
                && candidate.getDiplomaYear() != null;
    }

    private JobApplication.ApplicationStatus resolveStatus(JobApplication application) {
        if (!application.isDiplomaVerificationCompleted()) {
            return JobApplication.ApplicationStatus.DIPLOMA_PENDING_VERIFICATION;
        }
        if (!application.isScoringCompleted()) {
            return JobApplication.ApplicationStatus.SCORING_PENDING;
        }
        if (!application.isDiplomaVerified()) {
            return JobApplication.ApplicationStatus.DIPLOMA_NOT_FOUND;
        }
        return JobApplication.ApplicationStatus.SCORED;
    }
}
