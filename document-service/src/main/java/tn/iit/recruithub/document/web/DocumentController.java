package tn.iit.recruithub.document.web;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.iit.recruithub.document.dto.DocumentResponse;
import tn.iit.recruithub.document.dto.PresignedDownloadResponse;
import tn.iit.recruithub.document.service.DocumentService;

@RestController
@RequestMapping("/api/v1/documents")
@Validated
public class DocumentController {
    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public DocumentResponse upload(@RequestParam @NotNull Long applicationId,
            @RequestParam("file") MultipartFile file, JwtAuthenticationToken authentication) {
        return service.upload(applicationId, file, authentication);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public List<DocumentResponse> list(@RequestParam @NotNull Long applicationId,
                                       JwtAuthenticationToken authentication) {
        return service.list(applicationId, authentication);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public DocumentResponse get(@PathVariable UUID id, JwtAuthenticationToken authentication) {
        return service.get(id, authentication);
    }

    @GetMapping("/{id}/download-url")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public PresignedDownloadResponse downloadUrl(@PathVariable UUID id, JwtAuthenticationToken authentication) {
        return service.createDownloadUrl(id, authentication);
    }
}
