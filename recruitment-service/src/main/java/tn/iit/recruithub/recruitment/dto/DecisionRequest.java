package tn.iit.recruithub.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull Decision decision,
        @Size(max = 500) String comment
) {
    public enum Decision {
        ACCEPTED,
        REJECTED
    }
}
