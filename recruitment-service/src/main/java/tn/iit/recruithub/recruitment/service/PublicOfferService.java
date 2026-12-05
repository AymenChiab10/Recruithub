package tn.iit.recruithub.recruitment.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.iit.recruithub.recruitment.dto.PublicOfferPageResponse;
import tn.iit.recruithub.recruitment.dto.PublicOfferResponse;
import tn.iit.recruithub.recruitment.dto.PublicOfferFacetsResponse;
import tn.iit.recruithub.recruitment.exception.ResourceNotFoundException;
import tn.iit.recruithub.recruitment.model.Offer;
import tn.iit.recruithub.recruitment.repository.OfferRepository;

@Service
@Transactional(readOnly = true)
public class PublicOfferService {
    private final OfferRepository offers;

    public PublicOfferService(OfferRepository offers) {
        this.offers = offers;
    }

    public PublicOfferPageResponse search(String query, int page, int size, PublicOfferSort sort) {
        List<String> noSkills = List.of("__no_skill_filter__");
        Page<Long> ids = offers.findFilteredOfferIds(normalize(query), noSkills, 0, null, null,
                PageRequest.of(page, size, sort.toSpringSort()));
        return toPage(ids, page, size);
    }

    public PublicOfferPageResponse search(String query, List<String> skills, Integer minExperience,
                                          Integer maxExperience, int page, int size, JobBoardSort sort) {
        String normalizedQuery = normalize(query);
        List<String> normalizedSkills = skills == null ? List.of() : skills.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(java.util.Locale.ROOT)).distinct().toList();
        List<String> bindings = normalizedSkills.isEmpty() ? List.of("__no_skill_filter__") : normalizedSkills;
        PageRequest pageable = PageRequest.of(page, size, switch (sort) {
            case RECENT -> Sort.by(Sort.Order.desc("id"));
            case TITLE -> Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id"));
            case TITLE_DESC -> Sort.by(Sort.Order.desc("title"), Sort.Order.asc("id"));
            case EXPERIENCE_ASC -> Sort.by(Sort.Order.asc("requiredExperienceYears"), Sort.Order.asc("id"));
            case EXPERIENCE_DESC -> Sort.by(Sort.Order.desc("requiredExperienceYears"), Sort.Order.asc("id"));
            case RELEVANCE -> Sort.unsorted();
        });
        Page<Long> ids = sort == JobBoardSort.RELEVANCE && normalizedQuery != null
                ? offers.findRelevantOfferIds(normalizedQuery, bindings, normalizedSkills.size(),
                        minExperience, maxExperience, pageable)
                : offers.findFilteredOfferIds(normalizedQuery, bindings, normalizedSkills.size(),
                        minExperience, maxExperience, pageable);
        return toPage(ids, page, size);
    }

    private PublicOfferPageResponse toPage(Page<Long> ids, int page, int size) {
        if (ids.isEmpty()) return new PublicOfferPageResponse(List.of(), page, size,
                ids.getTotalElements(), ids.getTotalPages(), ids.hasNext());
        Map<Long, Offer> byId = offers.findWithSkillsByIdIn(ids.getContent()).stream()
                .collect(Collectors.toMap(Offer::getId, Function.identity()));
        List<PublicOfferResponse> content = ids.getContent().stream().map(byId::get)
                .map(this::toPublicOffer).toList();
        return new PublicOfferPageResponse(content, page, size, ids.getTotalElements(), ids.getTotalPages(), ids.hasNext());
    }

    public PublicOfferFacetsResponse facets() {
        List<PublicOfferFacetsResponse.SkillFacet> skills = offers.findPopularSkillFacets().stream()
                .map(row -> new PublicOfferFacetsResponse.SkillFacet((String) row[0], ((Number) row[1]).longValue()))
                .toList();
        Object[] counts = offers.countExperienceFacets();
        Object[] row = counts.length == 1 && counts[0] instanceof Object[] nested ? nested : counts;
        List<PublicOfferFacetsResponse.ExperienceFacet> experience = List.of(
                new PublicOfferFacetsResponse.ExperienceFacet("0-1", ((Number) row[0]).longValue()),
                new PublicOfferFacetsResponse.ExperienceFacet("2-4", ((Number) row[1]).longValue()),
                new PublicOfferFacetsResponse.ExperienceFacet("5+", ((Number) row[2]).longValue()),
                new PublicOfferFacetsResponse.ExperienceFacet("unknown", ((Number) row[3]).longValue()));
        return new PublicOfferFacetsResponse(skills, experience);
    }

    public List<PublicOfferResponse> similar(long id) {
        if (!offers.existsById(id)) throw new ResourceNotFoundException("Offer not found: " + id);
        List<Long> ids = offers.findSimilarOfferIds(id, PageRequest.of(0, 4));
        if (ids.isEmpty()) return List.of();
        Map<Long, Offer> byId = offers.findWithSkillsByIdIn(ids).stream()
                .collect(Collectors.toMap(Offer::getId, Function.identity()));
        return ids.stream().map(byId::get).map(this::toPublicOffer).toList();
    }

    public PublicOfferResponse find(Long id) {
        Offer offer = offers.findWithSkillsByIdIn(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + id));
        return toPublicOffer(offer);
    }

    private String normalize(String query) {
        if (query == null || query.isBlank()) return null;
        return query.trim();
    }

    private PublicOfferResponse toPublicOffer(Offer offer) {
        return new PublicOfferResponse(offer.getId(), offer.getTitle(), offer.getDescription(),
                List.copyOf(offer.getRequiredSkills()), offer.getRequiredExperienceYears());
    }

        public enum PublicOfferSort {
        TITLE_ASC("title", Sort.Direction.ASC),
        TITLE_DESC("title", Sort.Direction.DESC),
        EXPERIENCE_ASC("requiredExperienceYears", Sort.Direction.ASC),
        EXPERIENCE_DESC("requiredExperienceYears", Sort.Direction.DESC);

        private final String property;
        private final Sort.Direction direction;

        PublicOfferSort(String property, Sort.Direction direction) {
            this.property = property;
            this.direction = direction;
        }

        Sort toSpringSort() {
            return Sort.by(direction, property).and(Sort.by(Sort.Direction.ASC, "id"));
        }
    }

    public enum JobBoardSort { RECENT, RELEVANCE, TITLE, TITLE_DESC, EXPERIENCE_ASC, EXPERIENCE_DESC }
}
