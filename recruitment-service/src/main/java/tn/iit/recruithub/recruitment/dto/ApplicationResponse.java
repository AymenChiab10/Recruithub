package tn.iit.recruithub.recruitment.dto;

import java.time.Instant;

public record ApplicationResponse(
        Long id,
        Long candidateId,
        Long offerId,
        String status,
        Instant submittedAt,
        Double score,
        boolean diplomaVerified,
        boolean scoringCompleted,
        Instant decidedAt,
        String decidedBy,
        String decisionComment
) {
    public ApplicationResponse(Long id, Long candidateId, Long offerId, String status,
                               Instant submittedAt, Double score, boolean diplomaVerified) {
        this(id, candidateId, offerId, status, submittedAt, score, diplomaVerified,
                "SCORED".equals(status) || "DIPLOMA_NOT_FOUND".equals(status),
                null, null, null);
    }
}
