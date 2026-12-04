package tn.iit.recruithub.recruitment.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.iit.recruithub.recruitment.dto.ApplicationRequest;
import tn.iit.recruithub.recruitment.dto.ApplicationResponse;
import tn.iit.recruithub.recruitment.dto.CandidateResponse;
import tn.iit.recruithub.recruitment.service.RecruitmentService;

class RecruitmentControllerAuthorizationTest {
    private RecruitmentService service;
    private RecruitmentController controller;

    @BeforeEach
    void setUp() {
        service = mock(RecruitmentService.class);
        controller = new RecruitmentController(service);
    }

    @Test
    void candidateApplicationListContainsOnlyApplicationsForVerifiedEmailProfile() {
        when(service.findApplications()).thenReturn(List.of(
                application(1L, 10L), application(2L, 20L)));
        when(service.findCandidates()).thenReturn(List.of(
                candidate(10L, "candidate@example.test"), candidate(20L, "other@example.test")));

        List<ApplicationResponse> visible = controller.getApplications(
                authentication("candidate@example.test", "candidate", true));

        assertEquals(List.of(1L), visible.stream().map(ApplicationResponse::id).toList());
    }

    @Test
    void candidateCanSeeDecisionForTheirOwnApplication() {
        ApplicationResponse decided = new ApplicationResponse(1L, 10L, 99L, "ACCEPTED",
                Instant.EPOCH, 80.0, true, true, Instant.EPOCH, "recruiter-subject", "Bienvenue.");
        when(service.findApplications()).thenReturn(List.of(decided));
        when(service.findCandidates()).thenReturn(List.of(candidate(10L, "candidate@example.test")));

        List<ApplicationResponse> visible = controller.getApplications(
                authentication("candidate@example.test", "candidate", true));

        assertEquals("ACCEPTED", visible.get(0).status());
        assertEquals("Bienvenue.", visible.get(0).decisionComment());
    }

    @Test
    void candidateCannotSubmitAnApplicationForAnotherProfile() {
        when(service.findCandidate(10L)).thenReturn(candidate(10L, "other@example.test"));

        assertThrows(AccessDeniedException.class, () -> controller.createApplication(
                new ApplicationRequest(10L, 2L),
                authentication("candidate@example.test", "candidate", true)));
        verify(service, never()).createApplication(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void candidateCannotReadOrModifyAnotherCandidatesProfile() {
        CandidateResponse otherCandidate = candidate(20L, "other@example.test");
        when(service.findCandidate(20L)).thenReturn(otherCandidate);

        assertThrows(AccessDeniedException.class, () -> controller.getCandidate(
                20L, authentication("candidate@example.test", "candidate", true)));
        assertThrows(AccessDeniedException.class, () -> controller.updateCandidate(
                20L,
                new tn.iit.recruithub.recruitment.dto.CandidateRequest(
                        "Other", "Person", "other@example.test", List.of(), 0, null, null, null),
                authentication("candidate@example.test", "candidate", true)));
        verify(service, never()).updateCandidate(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void candidateCannotReadAnotherCandidatesApplication() {
        when(service.findApplication(99L)).thenReturn(application(99L, 20L));
        when(service.findCandidate(20L)).thenReturn(candidate(20L, "other@example.test"));

        assertThrows(AccessDeniedException.class, () -> controller.getApplication(
                99L, authentication("candidate@example.test", "candidate", true)));
    }

    @Test
    void candidateEmailMustBeVerifiedBeforeProfileAssociation() {
        assertThrows(AccessDeniedException.class, () -> controller.createCandidate(
                new tn.iit.recruithub.recruitment.dto.CandidateRequest(
                        "Candidate", "One", "candidate@example.test", List.of(), 0, null, null, null),
                authentication("candidate@example.test", "candidate", false)));
    }

    private JwtAuthenticationToken authentication(String email, String role, boolean verified) {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user")
                .claim("email", email).claim("email_verified", verified).build();
        return new JwtAuthenticationToken(jwt, List.of(
                new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(java.util.Locale.ROOT))));
    }

    private CandidateResponse candidate(Long id, String email) {
        return new CandidateResponse(id, "Test", "Person", email, List.of(), 0,
                null, null, null);
    }

    private ApplicationResponse application(Long id, Long candidateId) {
        return new ApplicationResponse(id, candidateId, 99L, "SCORED", Instant.EPOCH, 80.0, true);
    }
}
