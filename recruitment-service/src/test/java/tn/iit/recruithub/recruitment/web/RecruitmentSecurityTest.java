package tn.iit.recruithub.recruitment.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.web.servlet.MockMvc;
import tn.iit.recruithub.recruitment.service.RecruitmentService;
import tn.iit.recruithub.recruitment.dto.ApplicationResponse;

@WebMvcTest(RecruitmentController.class)
@Import(ResourceServerSecurityConfig.class)
class RecruitmentSecurityTest {
    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private JwtDecoder jwtDecoder;
    @MockBean
    private RecruitmentService service;

    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode("candidate-token")).thenReturn(jwt("candidate-token", "candidate"));
        when(jwtDecoder.decode("recruiter-token")).thenReturn(jwt("recruiter-token", "recruiter"));
        when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "admin"));
    }

    @Test
    void rejectsMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/candidates")).andExpect(status().isUnauthorized());
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new JwtValidationException("Invalid JWT", List.of(new OAuth2Error("invalid_token"))));
        when(jwtDecoder.decode("expired-token"))
                .thenThrow(new JwtValidationException("Expired JWT", List.of(new OAuth2Error("invalid_token"))));

        mockMvc.perform(get("/api/v1/candidates")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/candidates")
                        .header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsCandidateRoleForOfferCreationAndAllowsRecruiterRead() throws Exception {
        mockMvc.perform(post("/api/v1/offers")
                        .header("Authorization", "Bearer candidate-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"QA test offer\"}"))
                .andExpect(status().isForbidden());

        when(service.findCandidates()).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/candidates")
                        .header("Authorization", "Bearer recruiter-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/candidates")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
    }

    @Test
    void candidateCannotDecideAnApplication() throws Exception {
        mockMvc.perform(put("/api/v1/candidatures/42/decision")
                        .header("Authorization", "Bearer candidate-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"ACCEPTED\"}"))
                .andExpect(status().isForbidden());

        verify(service, never()).decideApplication(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void recruiterAndAdminCanRecordDecisions() throws Exception {
        when(service.decideApplication(
                org.mockito.ArgumentMatchers.eq(42L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("test-user")))
                .thenReturn(new ApplicationResponse(42L, 10L, 20L, "ACCEPTED",
                        Instant.now(), 80.0, true, true, Instant.now(), "test-user", null));

        for (String token : List.of("recruiter-token", "admin-token")) {
            mockMvc.perform(put("/api/v1/candidatures/42/decision")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"ACCEPTED\"}"))
                    .andExpect(status().isOk());
        }

        verify(service, times(2)).decideApplication(
                org.mockito.ArgumentMatchers.eq(42L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("test-user"));
    }

    @Test
    void decisionCommentIsLimitedToFiveHundredCharacters() throws Exception {
        String oversizedComment = "x".repeat(501);
        mockMvc.perform(put("/api/v1/candidatures/42/decision")
                        .header("Authorization", "Bearer recruiter-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"comment\":\"" + oversizedComment + "\"}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).decideApplication(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString());
    }

    private Jwt jwt(String token, String role) {
        return Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject("test-user")
                .claim("realm_access", Map.of("roles", List.of(role)))
                .claim("email", role + "@example.test")
                .claim("email_verified", true)
                .claim("exp", Instant.now().plusSeconds(600))
                .build();
    }
}
