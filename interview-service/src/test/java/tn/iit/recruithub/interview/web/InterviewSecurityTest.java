package tn.iit.recruithub.interview.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import tn.iit.recruithub.interview.config.ResourceServerSecurityConfig;
import tn.iit.recruithub.interview.service.InterviewService;

@WebMvcTest(InterviewController.class)
@Import(ResourceServerSecurityConfig.class)
class InterviewSecurityTest {
    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private JwtDecoder jwtDecoder;
    @MockBean
    private InterviewService service;

    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode("candidate-token")).thenReturn(jwt("candidate-token", "candidate"));
        when(jwtDecoder.decode("recruiter-token")).thenReturn(jwt("recruiter-token", "recruiter"));
        when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "admin"));
        when(jwtDecoder.decode("unknown-token")).thenReturn(jwt("unknown-token", "unknown"));
    }

    @Test
    void rejectsMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/interviews")).andExpect(status().isUnauthorized());
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new JwtValidationException("Invalid JWT", List.of(new OAuth2Error("invalid_token"))));
        when(jwtDecoder.decode("expired-token"))
                .thenThrow(new JwtValidationException("Expired JWT", List.of(new OAuth2Error("invalid_token"))));

        mockMvc.perform(get("/api/v1/interviews").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/interviews").header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsCandidateRoleForRecruiterOnlyOperationAndAllowsRecruiterRead() throws Exception {
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer candidate-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"applicationId":1,"startsAt":"2027-01-01T10:00:00Z",
                                 "endsAt":"2027-01-01T11:00:00Z"}
                                """))
                .andExpect(status().isForbidden());
        verify(service, never()).create(any(), any());

        when(service.findAll(any())).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer recruiter-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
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
