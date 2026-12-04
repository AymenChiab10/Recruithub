package tn.iit.recruithub.recruitment.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import org.springframework.stereotype.Component;
import tn.iit.recruithub.recruitment.model.JobApplication.ApplicationStatus;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;

@Component
public class RecruitmentMetrics {
    private final Counter applicationsCreated;
    private final Counter schedulerRuns;
    private final Counter schedulerRetries;

    public RecruitmentMetrics(MeterRegistry registry, ApplicationRepository applications) {
        applicationsCreated = Counter.builder("recruithub.applications.created")
                .description("Nombre de candidatures créées").register(registry);
        schedulerRuns = Counter.builder("recruithub.scheduler.executions")
                .description("Nombre d'exécutions du scheduler de reprise").register(registry);
        schedulerRetries = Counter.builder("recruithub.scheduler.retries")
                .description("Nombre de candidatures reprises par le scheduler").register(registry);
        registerStatusGauge(registry, applications, ApplicationStatus.SCORING_PENDING);
        registerStatusGauge(registry, applications, ApplicationStatus.DIPLOMA_PENDING_VERIFICATION);
    }

    public void applicationCreated() { applicationsCreated.increment(); }
    public void schedulerExecuted() { schedulerRuns.increment(); }
    public void schedulerRetried(long count) { schedulerRetries.increment(count); }

    private void registerStatusGauge(MeterRegistry registry, ApplicationRepository repository,
                                     ApplicationStatus status) {
        registry.gauge("recruithub.applications.pending", Tags.of("status", status.name()),
                repository, repo -> repo.countByStatus(status));
    }
}
