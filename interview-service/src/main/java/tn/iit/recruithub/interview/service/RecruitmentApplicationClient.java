package tn.iit.recruithub.interview.service;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class RecruitmentApplicationClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(300);
    private static final Duration READ_TIMEOUT = Duration.ofMillis(800);
    private final RestClient restClient;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public RecruitmentApplicationClient(RestClient.Builder builder,
                                        @Value("${recruithub.recruitment.url}") String recruitmentUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restClient = builder.requestFactory(requestFactory).baseUrl(recruitmentUrl).build();
        this.retry = Retry.of("recruitment-interview-client", RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(100))
                .retryOnException(RecruitmentApplicationClient::isTransientFailure)
                .build());
        this.circuitBreaker = CircuitBreaker.of("recruitment-interview-client",
                CircuitBreakerConfig.custom()
                        .slidingWindowSize(10)
                        .minimumNumberOfCalls(5)
                        .failureRateThreshold(50)
                        .waitDurationInOpenState(Duration.ofSeconds(10))
                        .recordException(RecruitmentApplicationClient::isTransientFailure)
                        .ignoreException(RecruitmentApplicationClient::isPermanentFailure)
                        .build());
    }

    public String candidateEmail(Long applicationId, String bearerToken) {
        return execute(() -> {
            JsonNode application = restClient.get()
                    .uri("/api/v1/candidatures/{id}", applicationId)
                    .header("Authorization", bearerToken)
                    .retrieve().body(JsonNode.class);
            if (application == null || !application.hasNonNull("candidateId")) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
            }
            JsonNode candidate = restClient.get()
                    .uri("/api/v1/candidates/{id}", application.get("candidateId").asLong())
                    .header("Authorization", bearerToken)
                    .retrieve().body(JsonNode.class);
            if (candidate == null || !candidate.hasNonNull("email")) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate profile not found");
            }
            return candidate.get("email").asText();
        });
    }

    private <T> T execute(Supplier<T> operation) {
        try {
            return circuitBreaker.executeSupplier(() -> retry.executeSupplier(operation));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().is4xxClientError()) {
                throw new ResponseStatusException(exception.getStatusCode(),
                        "Unable to verify application participant", exception);
            }
            throw unavailable(exception);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw unavailable(exception);
        }
    }

    private static boolean isTransientFailure(Throwable throwable) {
        if (throwable instanceof ResourceAccessException || throwable instanceof TimeoutException
                || throwable instanceof CallNotPermittedException) {
            return true;
        }
        return throwable instanceof RestClientResponseException response
                && response.getStatusCode().is5xxServerError();
    }

    private static boolean isPermanentFailure(Throwable throwable) {
        return throwable instanceof RestClientResponseException response
                && response.getStatusCode().is4xxClientError();
    }

    private static ResponseStatusException unavailable(Exception exception) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Recruitment Service is temporarily unavailable", exception);
    }
}
