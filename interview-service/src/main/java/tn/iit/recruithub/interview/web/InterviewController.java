package tn.iit.recruithub.interview.web;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.iit.recruithub.interview.dto.CreateInterviewRequest;
import tn.iit.recruithub.interview.dto.InterviewResponse;
import tn.iit.recruithub.interview.dto.UpdateInterviewStatusRequest;
import tn.iit.recruithub.interview.service.InterviewService;

@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {
    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public InterviewResponse create(@Valid @RequestBody CreateInterviewRequest request,
                                    JwtAuthenticationToken authentication) {
        return service.create(request, authentication);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public List<InterviewResponse> list(Authentication authentication) {
        return service.findAll(authentication);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public InterviewResponse get(@PathVariable Long id, Authentication authentication) {
        return service.find(id, authentication);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    public InterviewResponse updateStatus(@PathVariable Long id,
            @Valid @RequestBody UpdateInterviewStatusRequest request,
            JwtAuthenticationToken authentication) {
        return service.updateStatus(id, request.status(), authentication);
    }
}
