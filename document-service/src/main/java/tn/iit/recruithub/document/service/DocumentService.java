package tn.iit.recruithub.document.service;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.iit.recruithub.document.dto.DocumentResponse;
import tn.iit.recruithub.document.dto.PresignedDownloadResponse;
import tn.iit.recruithub.document.model.StoredDocument;
import tn.iit.recruithub.document.repository.StoredDocumentRepository;

@Service
@Transactional
public class DocumentService {
    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private final StoredDocumentRepository repository;
    private final RecruitmentApplicationClient recruitmentClient;
    private final DocumentFileValidator validator;
    private final MinioClient storageClient;
    private final MinioClient presignClient;
    private final String bucket;
    private final int presignSeconds;

    public DocumentService(StoredDocumentRepository repository, RecruitmentApplicationClient recruitmentClient,
            DocumentFileValidator validator,
            @org.springframework.beans.factory.annotation.Qualifier("minioClient") MinioClient minioClient,
            @org.springframework.beans.factory.annotation.Qualifier("minioPresignClient") MinioClient presignClient,
            @Value("${recruithub.documents.bucket}") String bucket,
            @Value("${recruithub.documents.presign-seconds}") int presignSeconds) {
        this.repository = repository;
        this.recruitmentClient = recruitmentClient;
        this.validator = validator;
        this.storageClient = minioClient;
        this.presignClient = presignClient;
        this.bucket = bucket;
        this.presignSeconds = Math.max(30, Math.min(600, presignSeconds));
    }

    public DocumentResponse upload(Long applicationId, MultipartFile file, JwtAuthenticationToken authentication) {
        String bearer = "Bearer " + authentication.getToken().getTokenValue();
        recruitmentClient.verifyApplicationAccess(applicationId, bearer);
        String uploader = verifiedEmail(authentication);
        byte[] content;
        try {
            content = file.getBytes();
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file");
        }
        String fileName = safeFileName(file.getOriginalFilename());
        String contentType = validator.validate(fileName, file.getContentType(), content);
        UUID id = UUID.randomUUID();
        String objectKey = id.toString();
        try {
            storageClient.putObject(PutObjectArgs.builder().bucket(bucket).object(objectKey)
                    .stream(new ByteArrayInputStream(content), content.length, -1)
                    .contentType(contentType).build());
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Document storage is unavailable");
        }

        StoredDocument document = new StoredDocument();
        document.setId(id);
        document.setApplicationId(applicationId);
        document.setOriginalFileName(fileName);
        document.setObjectKey(objectKey);
        document.setContentType(contentType);
        document.setSizeBytes(content.length);
        document.setUploadedBy(uploader);
        document.setUploadedAt(Instant.now());
        try {
            return DocumentResponse.from(repository.save(document));
        } catch (RuntimeException exception) {
            try {
                storageClient.removeObject(io.minio.RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
            } catch (Exception cleanupException) {
                log.warn("Could not remove uploaded object after metadata persistence failure", cleanupException);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(Long applicationId, JwtAuthenticationToken authentication) {
        recruitmentClient.verifyApplicationAccess(applicationId, "Bearer " + authentication.getToken().getTokenValue());
        return repository.findByApplicationIdOrderByUploadedAtDesc(applicationId).stream()
                .map(DocumentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(UUID id, JwtAuthenticationToken authentication) {
        StoredDocument document = find(id);
        authorize(document, authentication);
        return DocumentResponse.from(document);
    }

    @Transactional(readOnly = true)
    public PresignedDownloadResponse createDownloadUrl(UUID id, JwtAuthenticationToken authentication) {
        StoredDocument document = find(id);
        authorize(document, authentication);
        try {
            String url = presignClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET).bucket(bucket).object(document.getObjectKey())
                    .expiry(presignSeconds).build());
            return new PresignedDownloadResponse(id, url, Instant.now().plusSeconds(presignSeconds));
        } catch (Exception exception) {
            log.warn("Unable to create presigned download URL for document {}", id, exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to create download link");
        }
    }

    private StoredDocument find(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    }

    private void authorize(StoredDocument document, JwtAuthenticationToken authentication) {
        recruitmentClient.verifyApplicationAccess(document.getApplicationId(),
                "Bearer " + authentication.getToken().getTokenValue());
    }

    private String verifiedEmail(Authentication authentication) {
        if (!Boolean.TRUE.equals(((JwtAuthenticationToken) authentication).getToken().getClaimAsBoolean("email_verified"))) {
            throw new AccessDeniedException("A verified email address is required");
        }
        String email = ((JwtAuthenticationToken) authentication).getToken().getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("The access token has no email address");
        }
        return email;
    }

    private String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "document";
        }
        String normalized = fileName.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }
}
