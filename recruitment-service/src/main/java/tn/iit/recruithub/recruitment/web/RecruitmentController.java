package tn.iit.recruithub.recruitment.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.iit.recruithub.recruitment.dto.ApplicationRequest;
import tn.iit.recruithub.recruitment.dto.ApplicationResponse;
import tn.iit.recruithub.recruitment.dto.CandidateRequest;
import tn.iit.recruithub.recruitment.dto.CandidateResponse;
import tn.iit.recruithub.recruitment.dto.DecisionRequest;
import tn.iit.recruithub.recruitment.dto.OfferRequest;
import tn.iit.recruithub.recruitment.dto.OfferResponse;
import tn.iit.recruithub.recruitment.dto.RankedApplicationResponse;
import tn.iit.recruithub.recruitment.service.RecruitmentService;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class RecruitmentController {
    private final RecruitmentService service;

    public RecruitmentController(RecruitmentService service) {
        this.service = service;
    }

    @PostMapping("/candidates")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public CandidateResponse createCandidate(@Valid @RequestBody CandidateRequest request,
                                             Authentication authentication) {
        if (hasRole(authentication, "CANDIDATE") && !verifiedEmail(authentication).equalsIgnoreCase(request.email())) {
            throw new AccessDeniedException("A candidate can only create a profile for their verified email");
        }
        return service.createCandidate(request);
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public List<CandidateResponse> getCandidates(Authentication authentication) {
        List<CandidateResponse> candidates = service.findCandidates();
        if (hasRole(authentication, "CANDIDATE")) {
            String email = verifiedEmail(authentication);
            return candidates.stream().filter(candidate -> candidate.email().equalsIgnoreCase(email)).toList();
        }
        return candidates;
    }

    @GetMapping("/candidates/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public CandidateResponse getCandidate(@PathVariable Long id, Authentication authentication) {
        CandidateResponse candidate = service.findCandidate(id);
        assertCandidateOwner(authentication, candidate.email());
        return candidate;
    }

    @PutMapping("/candidates/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public CandidateResponse updateCandidate(@PathVariable Long id,
                                             @Valid @RequestBody CandidateRequest request,
                                             Authentication authentication) {
        CandidateResponse existing = service.findCandidate(id);
        assertCandidateOwner(authentication, existing.email());
        assertCandidateOwner(authentication, request.email());
        return service.updateCandidate(id, request);
    }

    @DeleteMapping("/candidates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public void deleteCandidate(@PathVariable Long id) {
        service.deleteCandidate(id);
    }

    @PostMapping("/offers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public OfferResponse createOffer(@Valid @RequestBody OfferRequest request) {
        return service.createOffer(request);
    }

    @GetMapping("/offers")
    public List<OfferResponse> getOffers() {
        return service.findOffers();
    }

    @GetMapping("/offers/{id}")
    public OfferResponse getOffer(@PathVariable Long id) {
        return service.findOffer(id);
    }

    @PutMapping("/offers/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public OfferResponse updateOffer(@PathVariable Long id,
                                     @Valid @RequestBody OfferRequest request) {
        return service.updateOffer(id, request);
    }

    @DeleteMapping("/offers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public void deleteOffer(@PathVariable Long id) {
        service.deleteOffer(id);
    }

    @PostMapping("/candidatures")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public ApplicationResponse createApplication(@Valid @RequestBody ApplicationRequest request,
                                                 Authentication authentication) {
        if (hasRole(authentication, "CANDIDATE")) {
            CandidateResponse candidate = service.findCandidate(request.candidateId());
            assertCandidateOwner(authentication, candidate.email());
        }
        return service.createApplication(request);
    }

    @GetMapping("/candidatures")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public List<ApplicationResponse> getApplications(Authentication authentication) {
        List<ApplicationResponse> applications = service.findApplications();
        if (hasRole(authentication, "CANDIDATE")) {
            String email = verifiedEmail(authentication);
            List<Long> ownedCandidateIds = service.findCandidates().stream()
                    .filter(candidate -> candidate.email().equalsIgnoreCase(email))
                    .map(CandidateResponse::id).toList();
            return applications.stream().filter(app -> ownedCandidateIds.contains(app.candidateId())).toList();
        }
        return applications;
    }

    @GetMapping("/candidatures/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public ApplicationResponse getApplication(@PathVariable Long id, Authentication authentication) {
        ApplicationResponse application = service.findApplication(id);
        assertApplicationOwner(authentication, application);
        return application;
    }

    @PutMapping("/candidatures/{id}/decision")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApplicationResponse decideApplication(@PathVariable Long id,
                                                 @Valid @RequestBody DecisionRequest request,
                                                 Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt)
                || jwt.getToken().getSubject() == null
                || jwt.getToken().getSubject().isBlank()) {
            throw new AccessDeniedException("A JWT subject is required to record the decision");
        }
        return service.decideApplication(id, request, jwt.getToken().getSubject());
    }

    @DeleteMapping("/candidatures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public void deleteApplication(@PathVariable Long id) {
        service.deleteApplication(id);
    }

    @GetMapping("/offers/{offerId}/ranking")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public List<RankedApplicationResponse> rankApplications(@PathVariable Long offerId) {
        return service.rankApplications(offerId);
    }

    private void assertApplicationOwner(Authentication authentication, ApplicationResponse application) {
        if (hasRole(authentication, "CANDIDATE")) {
            CandidateResponse candidate = service.findCandidate(application.candidateId());
            assertCandidateOwner(authentication, candidate.email());
        }
    }

    private void assertCandidateOwner(Authentication authentication, String candidateEmail) {
        if (hasRole(authentication, "CANDIDATE")
                && !verifiedEmail(authentication).equalsIgnoreCase(candidateEmail)) {
            throw new AccessDeniedException("Candidates may access only their own profile and applications");
        }
    }

    private String verifiedEmail(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwt)
                || !Boolean.TRUE.equals(jwt.getToken().getClaimAsBoolean("email_verified"))) {
            throw new AccessDeniedException("A verified email address is required");
        }
        String email = jwt.getToken().getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("The access token has no email address");
        }
        return email;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }
}
