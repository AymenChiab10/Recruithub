package tn.iit.recruithub.recruitment.dto;

import java.time.Instant;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;

public record PublicNewsPostResponse(
        Long id,
        String title,
        String summary,
        String content,
        Category category,
        boolean pinned,
        Instant publishedAt,
        String authorName
) { }
