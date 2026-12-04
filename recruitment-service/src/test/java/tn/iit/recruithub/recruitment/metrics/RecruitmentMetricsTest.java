package tn.iit.recruithub.recruitment.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import tn.iit.recruithub.recruitment.model.JobApplication.ApplicationStatus;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecruitmentMetricsTest {
    @Test
    void registersBusinessCountersAndLowCardinalityPendingGauges() {
        var registry = new SimpleMeterRegistry();
        var applications = mock(ApplicationRepository.class);
        when(applications.countByStatus(ApplicationStatus.SCORING_PENDING)).thenReturn(4L);
        when(applications.countByStatus(ApplicationStatus.DIPLOMA_PENDING_VERIFICATION)).thenReturn(2L);
        var metrics = new RecruitmentMetrics(registry, applications);

        metrics.applicationCreated();
        metrics.schedulerExecuted();
        metrics.schedulerRetried(3);

        assertEquals(1.0, registry.get("recruithub.applications.created").counter().count());
        assertEquals(1.0, registry.get("recruithub.scheduler.executions").counter().count());
        assertEquals(3.0, registry.get("recruithub.scheduler.retries").counter().count());
        assertEquals(4.0, registry.get("recruithub.applications.pending")
                .tag("status", "SCORING_PENDING").gauge().value());
        assertEquals(2.0, registry.get("recruithub.applications.pending")
                .tag("status", "DIPLOMA_PENDING_VERIFICATION").gauge().value());
    }
}
