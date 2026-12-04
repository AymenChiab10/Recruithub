package tn.iit.recruithub.recruitment.service;

import org.junit.jupiter.api.Test;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

class ApplicationRetrySchedulerTest {
    @Test
    void neverRetriesApplicationsWithFinalDecisionStatuses() {
        ApplicationRepository repository = mock(ApplicationRepository.class);
        ApplicationProcessingService processingService = mock(ApplicationProcessingService.class);
        JobApplication accepted = application(201L);
        accepted.setStatus(JobApplication.ApplicationStatus.ACCEPTED);
        JobApplication rejected = application(202L);
        rejected.setStatus(JobApplication.ApplicationStatus.REJECTED);
        List<JobApplication.ApplicationStatus> retryableStatuses = List.of(
                JobApplication.ApplicationStatus.DIPLOMA_PENDING_VERIFICATION,
                JobApplication.ApplicationStatus.SCORING_PENDING);
        when(repository.findByStatusIn(retryableStatuses)).thenReturn(List.of(accepted, rejected));
        when(repository.findByStatusAndSubmittedAtBefore(
                eq(JobApplication.ApplicationStatus.RECEIVED), any(Instant.class))).thenReturn(List.of());
        ApplicationRetryScheduler scheduler = new ApplicationRetryScheduler(repository, processingService, 300);

        scheduler.retryPendingApplications();

        verify(repository).findByStatusIn(retryableStatuses);
        verify(processingService, org.mockito.Mockito.never()).process(201L);
        verify(processingService, org.mockito.Mockito.never()).process(202L);
        verifyNoMoreInteractions(processingService);
    }

    @Test
    void retriesOnlyDiplomaAndScoringPendingApplications() {
        ApplicationRepository repository = mock(ApplicationRepository.class);
        ApplicationProcessingService processingService = mock(ApplicationProcessingService.class);
        JobApplication diplomaPending = application(101L);
        diplomaPending.setStatus(JobApplication.ApplicationStatus.DIPLOMA_PENDING_VERIFICATION);
        JobApplication scoringPending = application(102L);
        scoringPending.setStatus(JobApplication.ApplicationStatus.SCORING_PENDING);
        List<JobApplication.ApplicationStatus> retryableStatuses = List.of(
                JobApplication.ApplicationStatus.DIPLOMA_PENDING_VERIFICATION,
                JobApplication.ApplicationStatus.SCORING_PENDING);
        when(repository.findByStatusIn(retryableStatuses))
                .thenReturn(List.of(diplomaPending, scoringPending));
        ApplicationRetryScheduler scheduler = new ApplicationRetryScheduler(repository, processingService, 300);

        scheduler.retryPendingApplications();

        verify(repository).findByStatusIn(retryableStatuses);
        verify(repository).findByStatusAndSubmittedAtBefore(
                eq(JobApplication.ApplicationStatus.RECEIVED), any(Instant.class));
        verify(processingService).process(101L);
        verify(processingService).process(102L);
        verifyNoMoreInteractions(processingService);
    }

    @Test
    void retriesOnlyReceivedApplicationsOlderThanTheConfiguredThreshold() {
        ApplicationRepository repository = mock(ApplicationRepository.class);
        ApplicationProcessingService processingService = mock(ApplicationProcessingService.class);
        JobApplication oldReceived = application(103L);
        oldReceived.setStatus(JobApplication.ApplicationStatus.RECEIVED);
        oldReceived.setSubmittedAt(Instant.now().minusSeconds(301));
        JobApplication recentReceived = application(104L);
        recentReceived.setStatus(JobApplication.ApplicationStatus.RECEIVED);
        recentReceived.setSubmittedAt(Instant.now().minusSeconds(30));
        List<JobApplication> received = new ArrayList<>(List.of(oldReceived, recentReceived));
        when(repository.findByStatusAndSubmittedAtBefore(
                eq(JobApplication.ApplicationStatus.RECEIVED), any(Instant.class)))
                .thenAnswer(invocation -> {
                    Instant cutoff = invocation.getArgument(1);
                    return received.stream()
                            .filter(application -> application.getSubmittedAt().isBefore(cutoff))
                            .toList();
                });
        ApplicationRetryScheduler scheduler = new ApplicationRetryScheduler(repository, processingService, 300);

        scheduler.retryPendingApplications();

        verify(processingService).process(103L);
        verify(processingService, org.mockito.Mockito.never()).process(104L);
    }

    private JobApplication application(long id) {
        JobApplication application = new JobApplication();
        application.setId(id);
        return application;
    }
}
