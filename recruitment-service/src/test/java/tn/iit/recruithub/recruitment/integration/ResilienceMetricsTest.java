package tn.iit.recruithub.recruitment.integration;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import tn.iit.recruithub.recruitment.integration.grpc.MatchingGrpcClient;
import tn.iit.recruithub.recruitment.integration.soap.SoapDiplomaClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import tn.iit.recruithub.matching.grpc.ScoreResponse;
import tn.iit.recruithub.recruitment.model.JobApplication;

class ResilienceMetricsTest {
    @Test
    void bindsCircuitBreakerAndRetryMetersToTheApplicationRegistry() {
        var meterRegistry = new SimpleMeterRegistry();
        var matching = mock(MatchingGrpcClient.class);
        when(matching.calculateScore(any(JobApplication.class))).thenReturn(ScoreResponse.getDefaultInstance());
        var clients = new ResilientRemoteClients(mock(SoapDiplomaClient.class), matching,
                3, 0, meterRegistry);
        clients.calculateScore(new JobApplication());

        assertNotNull(meterRegistry.find("resilience4j.circuitbreaker.calls")
                .tag("name", "matching-service").meter());
        assertNotNull(meterRegistry.find("resilience4j.retry.calls")
                .tag("name", "matching-service").meter());
    }
}
