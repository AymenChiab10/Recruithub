package tn.iit.recruithub.recruitment.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;

import java.util.List;

@Component
public class ApplicationRetryScheduler {
    private final ApplicationRepository applicationRepository;
    private final ApplicationProcessingService processingService;
    private final long receivedAfterSeconds;

    public ApplicationRetryScheduler(ApplicationRepository applicationRepository,
                                     ApplicationProcessingService processingService,
                                     @Value("${recruithub.recruitment.received-retry-after-seconds:300}")
                                     long receivedAfterSeconds) {
        this.applicationRepository = applicationRepository;
        this.processingService = processingService;
        this.receivedAfterSeconds = receivedAfterSeconds;
    }

    @Scheduled(fixedDelayString = "${recruithub.recruitment.retry-delay-ms:30000}")
    public void retryPendingApplications() {
        List<JobApplication> pending = new ArrayList<>(applicationRepository.findByStatusIn(List.of(
                JobApplication.ApplicationStatus.DIPLOMA_PENDING_VERIFICATION,
                JobApplication.ApplicationStatus.SCORING_PENDING)));
        Instant receivedCutoff = Instant.now().minusSeconds(receivedAfterSeconds);
        pending.addAll(applicationRepository.findByStatusAndSubmittedAtBefore(
                JobApplication.ApplicationStatus.RECEIVED, receivedCutoff));
        pending.forEach(application -> processingService.process(application.getId()));
    }
}
