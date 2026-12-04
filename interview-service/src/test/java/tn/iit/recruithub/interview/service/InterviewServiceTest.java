package tn.iit.recruithub.interview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import tn.iit.recruithub.interview.dto.CreateInterviewRequest;
import tn.iit.recruithub.interview.dto.DomainEvent;
import tn.iit.recruithub.interview.events.InterviewOutboxWriter;
import tn.iit.recruithub.interview.model.Interview;
import tn.iit.recruithub.interview.repository.InterviewRepository;

@ExtendWith(MockitoExtension.class)
class InterviewServiceTest {
    @Mock
    private InterviewRepository repository;
    @Mock
    private RecruitmentApplicationClient recruitmentClient;
    @Mock
    private InterviewOutboxWriter outboxWriter;
    private InterviewService service;
    private Interview interview;

    @BeforeEach
    void setUp() {
        outboxWriter = org.mockito.Mockito.mock(InterviewOutboxWriter.class);
        service = new InterviewService(repository, recruitmentClient, outboxWriter);
        interview = new Interview();
        interview.setId(7L);
        interview.setApplicationId(12L);
        interview.setCandidateEmail("candidate@example.test");
        interview.setRecruiterEmail("recruiter@example.test");
        interview.setStartsAt(Instant.parse("2027-01-01T10:00:00Z"));
        interview.setEndsAt(Instant.parse("2027-01-01T11:00:00Z"));
    }

    @Test
    void permitsConfirmThenCompleteAndPublishesParticipantNotifications() {
        when(repository.findById(7L)).thenReturn(Optional.of(interview));
        when(repository.save(any(Interview.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("CONFIRMED", service.updateStatus(7L, Interview.Status.CONFIRMED,
                authentication("recruiter@example.test", "recruiter")).status());
        assertEquals("COMPLETED", service.updateStatus(7L, Interview.Status.COMPLETED,
                authentication("recruiter@example.test", "recruiter")).status());
        verify(outboxWriter, org.mockito.Mockito.times(4))
                .enqueue(any(DomainEvent.class), org.mockito.ArgumentMatchers.eq("7"));
    }

    @Test
    void candidateCannotCompleteAndTerminalInterviewsCannotChangeAgain() {
        interview.setStatus(Interview.Status.CONFIRMED);
        when(repository.findById(7L)).thenReturn(Optional.of(interview));
        assertThrows(AccessDeniedException.class, () -> service.updateStatus(7L, Interview.Status.COMPLETED,
                authentication("candidate@example.test", "candidate")));

        interview.setStatus(Interview.Status.CANCELLED);
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.updateStatus(7L, Interview.Status.CONFIRMED,
                        authentication("recruiter@example.test", "recruiter")));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void candidateCannotReadOrChangeAnotherParticipantsInterview() {
        when(repository.findById(7L)).thenReturn(Optional.of(interview));
        JwtAuthenticationToken otherCandidate = authentication("other@example.test", "candidate");

        assertThrows(AccessDeniedException.class, () -> service.find(7L, otherCandidate));
        assertThrows(AccessDeniedException.class,
                () -> service.updateStatus(7L, Interview.Status.CONFIRMED, otherCandidate));

        verify(repository, never()).save(any(Interview.class));
        verify(outboxWriter, never()).enqueue(any(DomainEvent.class), any());
    }

    @Test
    void requiresFutureUtcInstantsWithEndAfterStart() {
        JwtAuthenticationToken recruiter = authentication("recruiter@example.test", "recruiter");
        CreateInterviewRequest request = new CreateInterviewRequest(12L,
                Instant.now().minusSeconds(1), Instant.now().plusSeconds(10), null);
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(request, recruiter));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    private JwtAuthenticationToken authentication(String email, String role) {
        Jwt jwt = Jwt.withTokenValue("test")
                .header("alg", "none")
                .subject("user")
                .claim("email", email)
                .claim("email_verified", true)
                .build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase())));
    }
}
