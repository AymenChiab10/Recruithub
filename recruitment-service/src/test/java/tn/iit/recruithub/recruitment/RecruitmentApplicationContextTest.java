package tn.iit.recruithub.recruitment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.iit.recruithub.recruitment.events.OutboxEventRepository;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;
import tn.iit.recruithub.recruitment.repository.OfferRepository;
import tn.iit.recruithub.recruitment.model.Offer;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "recruithub.matching.grpc-port=1",
                "recruithub.recruitment.remote.retry-attempts=1",
                "recruithub.recruitment.retry-delay-ms=60000"
        })
class RecruitmentApplicationContextTest {
    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;
    @MockBean
    private JwtDecoder jwtDecoder;
    @Autowired
    private ApplicationRepository applicationRepository;
    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private OfferRepository offerRepository;

    @BeforeEach
    void provideRecruiterTestToken() {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("test-recruiter")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("email", "test-recruiter@example.test")
                .claim("email_verified", true)
                .claim("realm_access", Map.of("roles", List.of("recruiter")))
                .build();
        when(jwtDecoder.decode("test-token")).thenReturn(jwt);
    }

    @Test
    void persistsApplicationsWhenMatchingIsUnavailableAndServesTheOpenApi() {
        String baseUrl = "http://localhost:" + port;
        var swagger = restTemplate.getForEntity(baseUrl + "/swagger-ui/index.html", String.class);
        var openApi = restTemplate.getForEntity(baseUrl + "/openapi.yaml", String.class);
        assertEquals(HttpStatus.OK, swagger.getStatusCode());
        assertEquals(HttpStatus.OK, openApi.getStatusCode());
        assertTrue(openApi.getBody().contains("RecruitHub Recruitment API"));

        var candidateResponse = restTemplate.postForEntity(baseUrl + "/api/v1/candidates", authorized(Map.of(
                "firstName", "Test",
                "lastName", "Candidate",
                "email", "test-candidate@example.test",
                "skills", List.of("Java"),
                "experienceYears", 2)), Map.class);
        var offerResponse = restTemplate.postForEntity(baseUrl + "/api/v1/offers", authorized(Map.of(
                "title", "Backend Developer",
                "requiredSkills", List.of("Java"),
                "requiredExperienceYears", 1)), Map.class);
        assertEquals(HttpStatus.CREATED, candidateResponse.getStatusCode());
        assertEquals(HttpStatus.CREATED, offerResponse.getStatusCode());

        long candidateId = ((Number) candidateResponse.getBody().get("id")).longValue();
        long offerId = ((Number) offerResponse.getBody().get("id")).longValue();
        var applicationResponse = restTemplate.postForEntity(baseUrl + "/api/v1/candidatures", authorized(Map.of(
                "candidateId", candidateId,
                "offerId", offerId)), Map.class);

        assertEquals(HttpStatus.CREATED, applicationResponse.getStatusCode());
        assertEquals("SCORING_PENDING", applicationResponse.getBody().get("status"));
        long applicationId = ((Number) applicationResponse.getBody().get("id")).longValue();
        var persistedApplication = restTemplate.exchange(
                baseUrl + "/api/v1/candidatures/" + applicationId, HttpMethod.GET,
                authorized(null), Map.class);
        assertEquals(HttpStatus.OK, persistedApplication.getStatusCode());
        assertEquals("SCORING_PENDING", persistedApplication.getBody().get("status"));

        JobApplication application = applicationRepository.findById(applicationId).orElseThrow();
        application.setStatus(JobApplication.ApplicationStatus.SCORED);
        application.setDiplomaVerificationCompleted(true);
        application.setDiplomaVerified(true);
        application.setScoringCompleted(true);
        applicationRepository.save(application);

        var decisionResponse = restTemplate.exchange(
                baseUrl + "/api/v1/candidatures/" + applicationId + "/decision",
                HttpMethod.PUT,
                authorized(Map.of("decision", "ACCEPTED", "comment", "Votre profil correspond.")),
                Map.class);

        assertEquals(HttpStatus.OK, decisionResponse.getStatusCode());
        assertEquals("ACCEPTED", decisionResponse.getBody().get("status"));
        assertEquals("test-recruiter", decisionResponse.getBody().get("decidedBy"));
        assertEquals("Votre profil correspond.", decisionResponse.getBody().get("decisionComment"));
        assertTrue(outboxEventRepository.findAll().stream()
                .anyMatch(event -> event.getAggregateId().equals(Long.toString(applicationId))
                        && event.getType().equals("ApplicationDecided")));
    }

    @Test
    void exposesOnlyPaginatedPublicOfferFieldsWithoutAuthentication() {
        for (int index = 0; index < 55; index++) {
            Offer offer = new Offer();
            offer.setTitle("Public role " + index);
            offer.setDescription("Description " + index);
            offer.setRequiredSkills(index == 54 ? List.of("Java", "Spring", "Kubernetes") : List.of("Java", "Spring"));
            offer.setRequiredExperienceYears(index % 5);
            offerRepository.save(offer);
        }

        String baseUrl = "http://localhost:" + port;
        var response = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?size=50", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("max-age=60, public", response.getHeaders().getCacheControl());
        Map<?, ?> page = response.getBody();
        assertEquals(50, ((List<?>) page.get("content")).size());
        Map<?, ?> first = (Map<?, ?>) ((List<?>) page.get("content")).getFirst();
        assertEquals(java.util.Set.of("id", "title", "description", "requiredSkills", "requiredExperienceYears"),
                first.keySet());
        var titleSearch = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?q=Public", Map.class);
        assertEquals(HttpStatus.OK, titleSearch.getStatusCode());
        assertEquals(55, ((Number) titleSearch.getBody().get("totalElements")).intValue());
        var skillSearch = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?q=Kubernetes", Map.class);
        assertEquals(1, ((Number) skillSearch.getBody().get("totalElements")).intValue());
        Long firstId = ((Number) first.get("id")).longValue();
        var publicDetail = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/" + firstId, Map.class);
        assertEquals(HttpStatus.OK, publicDetail.getStatusCode());
        assertEquals(firstId, ((Number) publicDetail.getBody().get("id")).longValue());

        var invalidSize = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?size=51", String.class);
        assertEquals(HttpStatus.BAD_REQUEST, invalidSize.getStatusCode());
        var invalidSort = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?sort=internal", String.class);
        assertEquals(HttpStatus.BAD_REQUEST, invalidSort.getStatusCode());
        var missing = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/999999", String.class);
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
    }

    private HttpEntity<Map<String, Object>> authorized(Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("test-token");
        return new HttpEntity<>(body, headers);
    }
}
