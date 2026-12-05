package tn.iit.recruithub.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.security.oauth2.core.OAuth2Error;
import reactor.core.publisher.Mono;

import java.util.List;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.cloud.gateway.server.webflux.routes[0].id=recruitment-service",
                "spring.cloud.gateway.server.webflux.routes[0].uri=http://127.0.0.1:1",
                "spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/api/v1/**"
        })
class GatewayIntegrationTest {
    @Autowired
    private WebTestClient webTestClient;
    @MockBean
    private ReactiveJwtDecoder jwtDecoder;

    @org.junit.jupiter.api.BeforeEach
    void provideValidTestToken() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("iss", "http://localhost:8090/realms/recruithub")
                .subject("test-user")
                .claim("realm_access", java.util.Map.of("roles", List.of("candidate")))
                .build();
        when(jwtDecoder.decode(anyString())).thenReturn(Mono.just(jwt));
        when(jwtDecoder.decode("unknown-role-token")).thenReturn(Mono.just(Jwt.withTokenValue("unknown-role-token")
                .header("alg", "RS256")
                .claim("iss", "http://localhost:8090/realms/recruithub")
                .subject("test-user")
                .claim("realm_access", java.util.Map.of("roles", List.of("unknown")))
                .build()));
    }

    @Test
    void answersCorsPreflightForTheConfiguredFrontend() {
        webTestClient.options()
                .uri("/api/v1/offers")
                .header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().is2xxSuccessful()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:3000");
    }

    @Test
    void answersCorsPreflightForGatewayHealth() {
        webTestClient.options()
                .uri("/actuator/health")
                .header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .exchange()
                .expectStatus().is2xxSuccessful()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:3000");
    }

    @Test
    void keepsTheMinimalPublicGatewayHealthSignalOnTheApplicationPort() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody().json("{\"status\":\"UP\"}");
    }

    @Test
    void returnsBadGatewayWhenTheRecruitmentServiceCannotBeReached() {
        webTestClient.get()
                .uri("/api/v1/offers")
                .headers(headers -> headers.setBearerAuth("test-token"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY)
                .expectBody()
                .json("{\"error\":\"Upstream service unavailable\"}");
    }

    @Test
    void rejectsBusinessRequestsWithoutBearerAuthentication() {
        webTestClient.get()
                .uri("/api/v1/offers")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void allowsOnlyPublicOfferReadsWithoutAuthentication() {
        webTestClient.get()
                .uri("/api/v1/public/offers")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);

        webTestClient.post().uri("/api/v1/public/offers")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.put().uri("/api/v1/public/offers/1")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.delete().uri("/api/v1/public/offers/1")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.post().uri("/api/v1/offers")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.put().uri("/api/v1/offers/1")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.delete().uri("/api/v1/offers/1")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void allowsOnlyPublicNewsReadsWithoutAuthentication() {
        webTestClient.get().uri("/api/v1/public/news")
                .exchange().expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);
        webTestClient.get().uri("/api/v1/public/news/1")
                .exchange().expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);

        webTestClient.post().uri("/api/v1/public/news")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.put().uri("/api/v1/public/news/1")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.delete().uri("/api/v1/public/news/1")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.get().uri("/api/v1/news")
                .exchange().expectStatus().isUnauthorized();
        webTestClient.post().uri("/api/v1/news")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void rejectsInvalidBearerToken() {
        when(jwtDecoder.decode("invalid-token"))
                .thenReturn(Mono.error(new JwtValidationException("Invalid token",
                        List.of(new OAuth2Error("invalid_token")))));

        webTestClient.get()
                .uri("/api/v1/offers")
                .headers(headers -> headers.setBearerAuth("invalid-token"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void rejectsExpiredBearerToken() {
        when(jwtDecoder.decode("expired-token"))
                .thenReturn(Mono.error(new JwtValidationException("Token expired",
                        List.of(new OAuth2Error("invalid_token")))));

        webTestClient.get()
                .uri("/api/v1/offers")
                .headers(headers -> headers.setBearerAuth("expired-token"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void rejectsTokensWithoutARecruitHubRole() {
        webTestClient.get()
                .uri("/api/v1/offers")
                .headers(headers -> headers.setBearerAuth("unknown-role-token"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void neverExposesPrometheusMetricsThroughTheGateway() {
        webTestClient.get()
                .uri("/actuator/prometheus")
                .headers(headers -> headers.setBearerAuth("test-token"))
                .exchange()
                .expectStatus().isNotFound();
    }
}
