package tn.iit.recruithub.recruitment.dto;

import java.util.List;

public record PublicOfferPageResponse(
        List<PublicOfferResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {
}
