package tn.iit.recruithub.interview.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.iit.recruithub.interview.dto.CreateInterviewRequest;
import tn.iit.recruithub.interview.dto.DomainEvent;
import tn.iit.recruithub.interview.dto.InterviewResponse;
import tn.iit.recruithub.interview.events.InterviewOutboxWriter;
import tn.iit.recruithub.interview.model.Interview;
import tn.iit.recruithub.interview.repository.InterviewRepository;

@Service
@Transactional
public class InterviewService {
    private final InterviewRepository repository;
    private final RecruitmentApplicationClient recruitmentClient;
    private final InterviewOutboxWriter outboxWriter;

    public InterviewService(InterviewRepository repository, RecruitmentApplicationClient recruitmentClient,
                            InterviewOutboxWriter outboxWriter) {
        this.repository = repository;
        this.recruitmentClient = recruitmentClient;
        this.outboxWriter = outboxWriter;
    }

    public InterviewResponse create(CreateInterviewRequest request, JwtAuthenticationToken authentication) {
        requireRole(authentication, "RECRUITER", "ADMIN");
        if (request.startsAt().isBefore(Instant.now()) || !request.endsAt().isAfter(request.startsAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Interview start must be in the future and end must be after start (UTC instants)");
        }
        String candidateEmail = recruitmentClient.candidateEmail(
                request.applicationId(), "Bearer " + authentication.getToken().getTokenValue());
        Interview interview = new Interview();
        interview.setApplicationId(request.applicationId());
        interview.setCandidateEmail(candidateEmail);
        interview.setRecruiterEmail(verifiedEmail(authentication));
        interview.setStartsAt(request.startsAt());
        interview.setEndsAt(request.endsAt());
        interview.setMeetingUrl(request.meetingUrl());
        Interview saved = repository.save(interview);
        publish(saved, "interview.created", "Entretien planifié", "Un entretien a été planifié.");
        return InterviewResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> findAll(Authentication authentication) {
        if (hasRole(authentication, "RECRUITER") || hasRole(authentication, "ADMIN")) {
            return repository.findAll().stream().map(InterviewResponse::from).toList();
        }
        String email = verifiedEmail(authentication);
        return repository.findByCandidateEmailIgnoreCaseOrRecruiterEmailIgnoreCaseOrderByStartsAtAsc(email, email)
                .stream().map(InterviewResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public InterviewResponse find(Long id, Authentication authentication) {
        Interview interview = get(id);
        authorizeParticipant(interview, authentication);
        return InterviewResponse.from(interview);
    }

    public InterviewResponse updateStatus(Long id, Interview.Status next, JwtAuthenticationToken authentication) {
        Interview interview = get(id);
        authorizeParticipant(interview, authentication);
        boolean recruiter = hasRole(authentication, "RECRUITER") || hasRole(authentication, "ADMIN");
        if (next == Interview.Status.COMPLETED && !recruiter) {
            throw new AccessDeniedException("Only a recruiter or administrator can complete an interview");
        }
        if (!isAllowed(interview.getStatus(), next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Invalid interview status transition: " + interview.getStatus() + " -> " + next);
        }
        interview.setStatus(next);
        Interview saved = repository.save(interview);
        publish(saved, "interview." + next.name().toLowerCase(java.util.Locale.ROOT),
                "Entretien " + label(next), "L'entretien est maintenant au statut " + label(next) + ".");
        return InterviewResponse.from(saved);
    }

    private boolean isAllowed(Interview.Status current, Interview.Status next) {
        return switch (current) {
            case CREATED -> next == Interview.Status.CONFIRMED || next == Interview.Status.CANCELLED;
            case CONFIRMED -> next == Interview.Status.CANCELLED || next == Interview.Status.COMPLETED;
            case CANCELLED, COMPLETED -> false;
        };
    }

    private Interview get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Interview not found"));
    }

    private void authorizeParticipant(Interview interview, Authentication authentication) {
        if (hasRole(authentication, "RECRUITER") || hasRole(authentication, "ADMIN")) {
            return;
        }
        String email = verifiedEmail(authentication);
        if (!email.equalsIgnoreCase(interview.getCandidateEmail())
                && !email.equalsIgnoreCase(interview.getRecruiterEmail())) {
            throw new AccessDeniedException("Only interview participants may access this interview");
        }
    }

    private String verifiedEmail(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt)
                || !Boolean.TRUE.equals(jwt.getToken().getClaimAsBoolean("email_verified"))) {
            throw new AccessDeniedException("A verified email address is required");
        }
        String email = jwt.getToken().getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("The access token has no email address");
        }
        return email;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }

    private void requireRole(Authentication authentication, String... roles) {
        for (String role : roles) {
            if (hasRole(authentication, role)) {
                return;
            }
        }
        throw new AccessDeniedException("Only a recruiter or administrator may schedule interviews");
    }

    private void publish(Interview interview, String eventType, String subject, String message) {
        send(interview, interview.getCandidateEmail(), eventType, subject, message);
        send(interview, interview.getRecruiterEmail(), eventType, subject, message);
    }

    private void send(Interview interview, String recipient, String eventType, String subject, String message) {
        DomainEvent event = new DomainEvent(UUID.randomUUID().toString(), eventType, Instant.now(),
                interview.getApplicationId(), interview.getId(), recipient, subject, message);
        outboxWriter.enqueue(event, interview.getId().toString());
    }

    private String label(Interview.Status status) {
        return status.name().toLowerCase(java.util.Locale.ROOT);
    }
}
