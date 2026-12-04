package tn.iit.recruithub.interview.dto;

import java.time.Instant;
import tn.iit.recruithub.interview.model.Interview;

public record InterviewResponse(
        Long id, Long applicationId, String candidateEmail, String recruiterEmail,
        Instant startsAt, Instant endsAt, String meetingUrl, String status, Instant createdAt
) {
    public static InterviewResponse from(Interview interview) {
        return new InterviewResponse(interview.getId(), interview.getApplicationId(),
                interview.getCandidateEmail(), interview.getRecruiterEmail(), interview.getStartsAt(),
                interview.getEndsAt(), interview.getMeetingUrl(), interview.getStatus().name(),
                interview.getCreatedAt());
    }
}
