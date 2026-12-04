package tn.iit.recruithub.interview.dto;

import jakarta.validation.constraints.NotNull;
import tn.iit.recruithub.interview.model.Interview;

public record UpdateInterviewStatusRequest(@NotNull Interview.Status status) { }
