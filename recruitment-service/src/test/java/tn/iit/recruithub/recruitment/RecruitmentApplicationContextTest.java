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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "recruithub.matching.grpc-port=1",
                "recruithub.recruitment.remote.retry-attempts=1",
                "recruithub.recruitment.retry-delay-ms=60000",
                "recruithub.service-auth.token-uri=http://localhost/token",
                "recruithub.service-auth.client-id=test-client",
                "recruithub.service-auth.client-secret=test-secret"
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
                .claim("name", "Test Recruiter")
                .claim("realm_access", Map.of("roles", List.of("recruiter")))
                .build();
        when(jwtDecoder.decode("test-token")).thenReturn(jwt);
        when(jwtDecoder.decode("candidate-token")).thenReturn(jwt("candidate-token", "test-candidate", "candidate"));
        when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "test-admin", "admin"));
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
        var writeDenied = restTemplate.postForEntity(baseUrl + "/api/v1/public/offers",
                Map.of("title", "Should not write"), String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, writeDenied.getStatusCode());
        var missing = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/999999", String.class);
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
    }

    @Test
    void jobBoardCombinesFiltersSortsPagesAndReturnsDatabaseFacetsAndSimilarOffers() {
        String baseUrl = "http://localhost:" + port;
        var baselineFacets = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/facets", Map.class).getBody();
        Map<?, ?> baselineExp = ((List<Map<?, ?>>) baselineFacets.get("experience")).stream()
                .filter(item -> "2-4".equals(item.get("range"))).findFirst().orElseThrow();
        long baselineTwoToFour = ((Number) baselineExp.get("count")).longValue();
        Offer composite = offer("Board exact composite", "needle in description", List.of("BoardJava", "BoardSpring"), 3);
        Offer recent = offer("Board recent exact composite", "needle in description", List.of("BoardJava", "BoardSpring"), 3);
        Offer wrongExperience = offer("Board excluded experience", "needle in description", List.of("BoardJava", "BoardSpring"), 7);
        Offer missingSkill = offer("Board excluded skill", "needle in description", List.of("BoardJava"), 3);
        offerRepository.saveAll(List.of(composite, recent, wrongExperience, missingSkill));

        var combined = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?q=needle&skills=BoardJava&skills=BoardSpring&minExperience=2&maxExperience=4&sort=relevance", Map.class);
        assertEquals(HttpStatus.OK, combined.getStatusCode());
        assertEquals("max-age=60, public", combined.getHeaders().getCacheControl());
        assertEquals(2, ((Number) combined.getBody().get("totalElements")).intValue());
        List<?> page = (List<?>) combined.getBody().get("content");
        assertEquals("Board recent exact composite", ((Map<?, ?>) page.getFirst()).get("title"));
        assertEquals(java.util.Set.of("id", "title", "description", "requiredSkills", "requiredExperienceYears"),
                ((Map<?, ?>) page.getFirst()).keySet());

        var firstPage = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?skills=BoardJava&skills=BoardSpring&size=1&page=0&sort=title", Map.class);
        var secondPage = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?skills=BoardJava&skills=BoardSpring&size=1&page=1&sort=title", Map.class);
        assertEquals(3, ((Number) firstPage.getBody().get("totalPages")).intValue());
        assertNotEquals(((Map<?, ?>) ((List<?>) firstPage.getBody().get("content")).getFirst()).get("id"),
                ((Map<?, ?>) ((List<?>) secondPage.getBody().get("content")).getFirst()).get("id"));

        var beforeFacets = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/facets", Map.class);
        assertEquals(HttpStatus.OK, beforeFacets.getStatusCode());
        assertEquals("max-age=60, public", beforeFacets.getHeaders().getCacheControl());
        List<?> popularSkills = (List<?>) beforeFacets.getBody().get("skills");
        Map<?, ?> javaFacet = popularSkills.stream().map(Map.class::cast)
                .filter(item -> "boardjava".equals(item.get("skill"))).findFirst().orElseThrow();
        assertEquals(4, ((Number) javaFacet.get("count")).intValue());
        Map<?, ?> twoToFour = ((List<Map<?, ?>>) beforeFacets.getBody().get("experience")).stream()
                .filter(item -> "2-4".equals(item.get("range"))).findFirst().orElseThrow();
        assertEquals(baselineTwoToFour + 3, ((Number) twoToFour.get("count")).longValue());

        Offer similarTarget = offer("Similarity target", "Target", List.of("SimilarFacetOne", "SimilarFacetTwo"), 2);
        Offer bestSimilar = offer("Best similar", "Shares two", List.of("SimilarFacetOne", "SimilarFacetTwo"), 4);
        Offer nextSimilar = offer("Next similar", "Shares one", List.of("SimilarFacetOne"), 1);
        offerRepository.saveAll(List.of(similarTarget, bestSimilar, nextSimilar));
        var similarResponse = restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/" + similarTarget.getId() + "/similar", List.class);
        assertEquals(HttpStatus.OK, similarResponse.getStatusCode());
        List<?> similarResults = similarResponse.getBody();
        assertEquals(2, similarResults.size());
        assertEquals("Best similar", ((Map<?, ?>) similarResults.getFirst()).get("title"));
        assertTrue(similarResults.stream().map(Map.class::cast).noneMatch(item -> item.get("id").equals(similarTarget.getId())));
        assertEquals(HttpStatus.NOT_FOUND, restTemplate.getForEntity(baseUrl + "/api/v1/public/offers/999999/similar", String.class).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST, restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?minExperience=5&maxExperience=1", String.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, restTemplate.getForEntity(baseUrl + "/api/v1/public/offers?sort=relevance", String.class).getStatusCode());
    }

    private Offer offer(String title, String description, List<String> skills, Integer years) {
        Offer offer = new Offer(); offer.setTitle(title); offer.setDescription(description);
        offer.setRequiredSkills(skills); offer.setRequiredExperienceYears(years); return offer;
    }

    @Test
    void newsManagementIsRoleAndOwnerProtectedAndPublicNewsHidesDrafts() {
        String baseUrl = "http://localhost:" + port;
        var noToken = restTemplate.getForEntity(baseUrl + "/api/v1/news", String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, noToken.getStatusCode());
        var candidateList = restTemplate.exchange(baseUrl + "/api/v1/news", HttpMethod.GET,
                authorized(null, "candidate-token"), String.class);
        assertEquals(HttpStatus.FORBIDDEN, candidateList.getStatusCode());

        Map<String, Object> input = newsInput("News ownership fixture", false);
        var ownDraft = restTemplate.postForEntity(baseUrl + "/api/v1/news", authorized(input), Map.class);
        assertEquals(HttpStatus.CREATED, ownDraft.getStatusCode());
        long ownId = ((Number) ownDraft.getBody().get("id")).longValue();
        assertEquals("DRAFT", ownDraft.getBody().get("status"));
        assertEquals("test-recruiter", ownDraft.getBody().get("authorId"));
        assertEquals("Test Recruiter", ownDraft.getBody().get("authorName"));
        assertEquals(HttpStatus.OK, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId,
                HttpMethod.PUT, authorized(newsInput("News ownership fixture edited", false)), Map.class)
                .getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId,
                HttpMethod.GET, authorized(null, "candidate-token"), String.class).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, restTemplate.postForEntity(baseUrl + "/api/v1/news",
                authorized(newsInput("Candidate news fixture", false), "candidate-token"), String.class).getStatusCode());
        for (String action : List.of("publish", "unpublish")) {
            assertEquals(HttpStatus.FORBIDDEN, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId + "/" + action,
                    HttpMethod.PUT, authorized(null, "candidate-token"), String.class).getStatusCode());
        }
        assertEquals(HttpStatus.FORBIDDEN, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId,
                HttpMethod.PUT, authorized(newsInput("Candidate edit fixture", false), "candidate-token"), String.class)
                .getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId,
                HttpMethod.DELETE, authorized(null, "candidate-token"), String.class).getStatusCode());
        var hiddenDraft = restTemplate.getForEntity(baseUrl + "/api/v1/public/news/" + ownId, String.class);
        assertEquals(HttpStatus.NOT_FOUND, hiddenDraft.getStatusCode());

        var published = restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId + "/publish", HttpMethod.PUT,
                authorized(null), Map.class);
        assertEquals(HttpStatus.OK, published.getStatusCode());
        assertEquals("PUBLISHED", published.getBody().get("status"));
        Object firstPublishedAt = published.getBody().get("publishedAt");
        var publicDetail = restTemplate.getForEntity(baseUrl + "/api/v1/public/news/" + ownId, Map.class);
        assertEquals(HttpStatus.OK, publicDetail.getStatusCode());
        assertEquals("max-age=60, public", publicDetail.getHeaders().getCacheControl());
        assertTrue(Math.abs(java.time.Duration.between(Instant.parse((String) firstPublishedAt),
                Instant.parse((String) publicDetail.getBody().get("publishedAt"))).toMillis()) <= 1);
        assertEquals("Test Recruiter", publicDetail.getBody().get("authorName"));
        assertTrue(!publicDetail.getBody().containsKey("authorId"));
        assertTrue(!publicDetail.getBody().containsKey("email"));
        assertEquals(HttpStatus.CONFLICT, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId + "/publish",
                HttpMethod.PUT, authorized(null), String.class).getStatusCode());

        var otherDraft = restTemplate.postForEntity(baseUrl + "/api/v1/news",
                authorized(newsInput("News admin-owned fixture", false), "admin-token"), Map.class);
        long otherId = ((Number) otherDraft.getBody().get("id")).longValue();
        assertEquals(HttpStatus.FORBIDDEN, restTemplate.exchange(baseUrl + "/api/v1/news/" + otherId,
                HttpMethod.PUT, authorized(newsInput("News changed by another recruiter", false)), String.class)
                .getStatusCode());
        assertEquals(HttpStatus.OK, restTemplate.exchange(baseUrl + "/api/v1/news/" + otherId,
                HttpMethod.PUT, authorized(newsInput("News admin update fixture", true), "admin-token"), Map.class)
                .getStatusCode());
        assertEquals(HttpStatus.OK, restTemplate.exchange(baseUrl + "/api/v1/news/" + otherId + "/publish",
                HttpMethod.PUT, authorized(null, "admin-token"), Map.class).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, restTemplate.exchange(baseUrl + "/api/v1/news/" + otherId,
                HttpMethod.DELETE, authorized(null, "admin-token"), String.class).getStatusCode());

        var unpublish = restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId + "/unpublish", HttpMethod.PUT,
                authorized(null), Map.class);
        assertEquals(HttpStatus.OK, unpublish.getStatusCode());
        assertTrue(Math.abs(java.time.Duration.between(Instant.parse((String) firstPublishedAt),
                Instant.parse((String) unpublish.getBody().get("publishedAt"))).toMillis()) <= 1);
        assertEquals(HttpStatus.NOT_FOUND,
                restTemplate.getForEntity(baseUrl + "/api/v1/public/news/" + ownId, String.class).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, restTemplate.exchange(baseUrl + "/api/v1/news/" + ownId + "/unpublish",
                HttpMethod.PUT, authorized(null), String.class).getStatusCode());
    }

    @Test
    void publicNewsIsPaginatedSortedAndRejectsUnsafeMarkdownInputs() {
        String baseUrl = "http://localhost:" + port;
        var recent = restTemplate.postForEntity(baseUrl + "/api/v1/news",
                authorized(newsInput("News sort fixture recent", false)), Map.class).getBody();
        var pinned = restTemplate.postForEntity(baseUrl + "/api/v1/news",
                authorized(newsInput("News sort fixture pinned", true)), Map.class).getBody();
        long recentId = ((Number) recent.get("id")).longValue();
        long pinnedId = ((Number) pinned.get("id")).longValue();
        for (long id : List.of(recentId, pinnedId)) {
            assertEquals(HttpStatus.OK, restTemplate.exchange(baseUrl + "/api/v1/news/" + id + "/publish",
                    HttpMethod.PUT, authorized(null), Map.class).getStatusCode());
        }

        var publicList = restTemplate.getForEntity(baseUrl + "/api/v1/public/news?q=fixture", Map.class);
        assertEquals(HttpStatus.OK, publicList.getStatusCode());
        List<?> listed = (List<?>) publicList.getBody().get("content");
        assertEquals(2, listed.size());
        assertEquals(pinnedId, ((Number) ((Map<?, ?>) listed.getFirst()).get("id")).longValue());
        assertEquals(HttpStatus.BAD_REQUEST,
                restTemplate.getForEntity(baseUrl + "/api/v1/public/news?size=21", String.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                restTemplate.exchange(baseUrl + "/api/v1/public/news?category=UNKNOWN", HttpMethod.GET,
                        authorized(null), String.class).getStatusCode());

        for (int field = 0; field < 3; field++) {
            for (String attack : List.of("<script>alert(1)</script>", "[lien](javascript:alert(1))")) {
                Map<String, Object> unsafe = newsInput("News injection fixture", false);
                unsafe.put(List.of("title", "summary", "content").get(field), attack);
                assertEquals(HttpStatus.BAD_REQUEST, restTemplate.postForEntity(baseUrl + "/api/v1/news",
                        authorized(unsafe), String.class).getStatusCode());
            }
        }
    }

    private Map<String, Object> newsInput(String title, boolean pinned) {
        return new java.util.LinkedHashMap<>(Map.of(
                "title", title,
                "summary", "Une actualité de test suffisamment longue.",
                "content", "Texte **Markdown** valide.",
                "category", "PLATEFORME",
                "pinned", pinned));
    }

    private HttpEntity<Map<String, Object>> authorized(Map<String, Object> body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }

    private Jwt jwt(String token, String subject, String role) {
        Instant now = Instant.now();
        return Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("email", subject + "@example.test")
                .claim("email_verified", true)
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
    }

    private HttpEntity<Map<String, Object>> authorized(Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("test-token");
        return new HttpEntity<>(body, headers);
    }
}
