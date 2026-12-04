package tn.iit.recruithub.recruitment.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.iit.recruithub.recruitment.dto.PublicOfferPageResponse;
import tn.iit.recruithub.recruitment.dto.PublicOfferResponse;
import tn.iit.recruithub.recruitment.service.PublicOfferService;

@RestController
@RequestMapping("/api/v1/public/offers")
public class PublicOfferController {
    private final PublicOfferService service;

    public PublicOfferController(PublicOfferService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<PublicOfferPageResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "TITLE_ASC") String sort) {
        if (page < 0) throw badRequest("page must be zero or greater");
        if (size < 1 || size > 50) throw badRequest("size must be between 1 and 50");
        if (q != null && q.length() > 100) throw badRequest("q must be at most 100 characters");
        PublicOfferService.PublicOfferSort selectedSort;
        try {
            selectedSort = PublicOfferService.PublicOfferSort.valueOf(sort);
        } catch (IllegalArgumentException exception) {
            throw badRequest("sort must be TITLE_ASC, TITLE_DESC, EXPERIENCE_ASC or EXPERIENCE_DESC");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.search(q, page, size, selectedSort));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicOfferResponse> get(@PathVariable Long id) {
        if (id < 1) throw badRequest("id must be a positive integer");
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.find(id));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
