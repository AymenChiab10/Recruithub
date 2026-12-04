package tn.iit.recruithub.document.dto;

import java.time.Instant;
import java.util.UUID;
import tn.iit.recruithub.document.model.StoredDocument;

public record DocumentResponse(UUID id, Long applicationId, String fileName, String contentType,
                               long sizeBytes, Instant uploadedAt) {
    public static DocumentResponse from(StoredDocument document) {
        return new DocumentResponse(document.getId(), document.getApplicationId(),
                document.getOriginalFileName(), document.getContentType(),
                document.getSizeBytes(), document.getUploadedAt());
    }
}
