package tn.iit.recruithub.document.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.web.servlet.MockMvc;
import tn.iit.recruithub.document.config.ResourceServerSecurityConfig;
import tn.iit.recruithub.document.service.DocumentService;

@WebMvcTest(DocumentController.class)
@Import(ResourceServerSecurityConfig.class)
class DocumentSecurityTest {
    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private JwtDecoder jwtDecoder;
    @MockBean
    private DocumentService service;

    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode("candidate-token")).thenReturn(jwt("candidate-token", "candidate"));
        when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "admin"));
        when(jwtDecoder.decode("unknown-token")).thenReturn(jwt("unknown-token", "unknown"));
    }

    @Test
    void rejectsMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7"))
                .andExpect(status().isUnauthorized());
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new JwtValidationException("Invalid JWT", List.of(new OAuth2Error("invalid_token"))));
        when(jwtDecoder.decode("expired-token"))
                .thenThrow(new JwtValidationException("Expired JWT", List.of(new OAuth2Error("invalid_token"))));

        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7")
                        .header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsUnknownRoleAndAllowsCandidateAccessToTheirDocumentScope() throws Exception {
        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7")
                        .header("Authorization", "Bearer unknown-token"))
                .andExpect(status().isForbidden());
        verify(service, never()).list(any(), any());

        when(service.list(any(), any())).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7")
                        .header("Authorization", "Bearer candidate-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/documents").param("applicationId", "7")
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
