package tn.iit.recruithub.recruitment.dto;

import java.time.Instant;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;
import tn.iit.recruithub.recruitment.model.NewsPost.Status;

public record NewsManagementResponse(
        Long id,
        String title,
        String summary,
        String content,
        Category category,
        Status status,
        boolean pinned,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt,
        String authorId,
        String authorName
) { }
