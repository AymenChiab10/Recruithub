package tn.iit.recruithub.interview.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateInterviewRequest(
        @NotNull Long applicationId,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        String meetingUrl
) { }
