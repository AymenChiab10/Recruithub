package tn.iit.recruithub.recruitment.web;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.iit.recruithub.recruitment.dto.NewsManagementResponse;
import tn.iit.recruithub.recruitment.dto.NewsUpsertRequest;
import tn.iit.recruithub.recruitment.dto.PublicNewsPageResponse;
import tn.iit.recruithub.recruitment.dto.PublicNewsPostResponse;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;
import tn.iit.recruithub.recruitment.model.NewsPost.Status;
import tn.iit.recruithub.recruitment.service.NewsService;

@RestController
public class NewsController {
    private final NewsService service;

    public NewsController(NewsService service) { this.service = service; }

    @GetMapping("/api/v1/public/news")
    public ResponseEntity<PublicNewsPageResponse> publicNews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) String q) {
        if (q != null && q.length() > 200) throw badRequest("q ne peut pas dépasser 200 caractères");
        return ResponseEntity.ok().cacheControl(publicCache())
                .body(service.findPublished(page, size, category, q));
    }

    @GetMapping("/api/v1/public/news/{id}")
    public ResponseEntity<PublicNewsPostResponse> publicNewsById(@PathVariable Long id) {
        return ResponseEntity.ok().cacheControl(publicCache()).body(service.findPublished(id));
    }

    @GetMapping("/api/v1/news")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public List<NewsManagementResponse> news(@RequestParam(required = false) Status status,
                                             @RequestParam(required = false) Category category,
                                             Authentication authentication) {
        return service.findForManagement(status, category, subject(authentication), isAdmin(authentication));
    }

    @GetMapping("/api/v1/news/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public NewsManagementResponse newsById(@PathVariable Long id, Authentication authentication) {
        return service.findForManagement(id, subject(authentication), isAdmin(authentication));
    }

    @PostMapping("/api/v1/news")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<NewsManagementResponse> create(@Valid @RequestBody NewsUpsertRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, subject(authentication),
                displayName(authentication)));
    }

    @PutMapping("/api/v1/news/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public NewsManagementResponse update(@PathVariable Long id, @Valid @RequestBody NewsUpsertRequest request,
                                         Authentication authentication) {
        return service.update(id, request, subject(authentication), isAdmin(authentication));
    }

    @PutMapping("/api/v1/news/{id}/publish")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public NewsManagementResponse publish(@PathVariable Long id, Authentication authentication) {
        return service.publish(id, subject(authentication), isAdmin(authentication));
    }

    @PutMapping("/api/v1/news/{id}/unpublish")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public NewsManagementResponse unpublish(@PathVariable Long id, Authentication authentication) {
        return service.unpublish(id, subject(authentication), isAdmin(authentication));
    }

    @DeleteMapping("/api/v1/news/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        service.delete(id, subject(authentication), isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    private CacheControl publicCache() {
        return CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic();
    }

    private String subject(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwt) return jwt.getToken().getSubject();
        throw new org.springframework.security.access.AccessDeniedException("Un sujet JWT est requis");
    }

    private String displayName(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwt) {
            String name = jwt.getToken().getClaimAsString("name");
            if (name == null || name.isBlank()) name = jwt.getToken().getClaimAsString("preferred_username");
            if (name != null && !name.isBlank()) return name.substring(0, Math.min(name.length(), 150));
        }
        return "Recruteur";
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
