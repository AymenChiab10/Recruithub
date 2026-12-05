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
import tn.iit.recruithub.recruitment.dto.PublicOfferFacetsResponse;
import tn.iit.recruithub.recruitment.service.PublicOfferService;
import java.util.List;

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
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) Integer minExperience,
            @RequestParam(required = false) Integer maxExperience,
            @RequestParam(defaultValue = "recent") String sort) {
        if (page < 0) throw badRequest("page must be zero or greater");
        if (size < 1 || size > 50) throw badRequest("size must be between 1 and 50");
        if (q != null && q.length() > 100) throw badRequest("q must be at most 100 characters");
        validateFilters(q, skills, minExperience, maxExperience, sort);
        sort = sort.toUpperCase(java.util.Locale.ROOT);
        PublicOfferService.JobBoardSort selectedSort = switch (sort) {
            case "RECENT" -> PublicOfferService.JobBoardSort.RECENT;
            case "RELEVANCE" -> PublicOfferService.JobBoardSort.RELEVANCE;
            case "TITLE", "TITLE_ASC" -> PublicOfferService.JobBoardSort.TITLE;
            case "TITLE_DESC" -> PublicOfferService.JobBoardSort.TITLE_DESC;
            case "EXPERIENCE_ASC" -> PublicOfferService.JobBoardSort.EXPERIENCE_ASC;
            case "EXPERIENCE_DESC" -> PublicOfferService.JobBoardSort.EXPERIENCE_DESC;
            default -> throw badRequest("sort must be recent, relevance, title or a supported legacy sort");
        };
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.search(q, skills, minExperience, maxExperience, page, size, selectedSort));
    }

    private void validateFilters(String q, List<String> skills, Integer minExperience,
                                 Integer maxExperience, String sort) {
        if (q != null && q.length() > 100) throw badRequest("q must be at most 100 characters");
        if (minExperience != null && (minExperience < 0 || minExperience > 80)) throw badRequest("minExperience must be between 0 and 80");
        if (maxExperience != null && (maxExperience < 0 || maxExperience > 80)) throw badRequest("maxExperience must be between 0 and 80");
        if (minExperience != null && maxExperience != null && minExperience > maxExperience) throw badRequest("minExperience must not exceed maxExperience");
        if (skills != null && (skills.size() > 10 || skills.stream().anyMatch(skill -> skill == null || skill.isBlank() || skill.length() > 50))) {
            throw badRequest("skills must contain at most 10 non-empty values of 50 characters or fewer");
        }
        if (sort.equalsIgnoreCase("relevance") && (q == null || q.isBlank())) throw badRequest("sort=relevance requires q");
    }

    @GetMapping("/facets")
    public ResponseEntity<PublicOfferFacetsResponse> facets() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.facets());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicOfferResponse> get(@PathVariable Long id) {
        if (id < 1) throw badRequest("id must be a positive integer");
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.find(id));
    }

    @GetMapping("/{id}/similar")
    public ResponseEntity<List<PublicOfferResponse>> similar(@PathVariable Long id) {
        if (id < 1) throw badRequest("id must be a positive integer");
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofSeconds(60)).cachePublic())
                .body(service.similar(id));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
