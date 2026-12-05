package tn.iit.recruithub.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;

public record NewsUpsertRequest(
        @NotBlank @Size(min = 5, max = 150) String title,
        @NotBlank @Size(min = 10, max = 300) String summary,
        @NotBlank @Size(min = 1, max = 20_000) String content,
        @NotNull Category category,
        boolean pinned
) { }
