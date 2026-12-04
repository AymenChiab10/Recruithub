package tn.iit.recruithub.document.dto;

import java.time.Instant;
import java.util.UUID;

public record PresignedDownloadResponse(UUID id, String downloadUrl, Instant expiresAt) { }
