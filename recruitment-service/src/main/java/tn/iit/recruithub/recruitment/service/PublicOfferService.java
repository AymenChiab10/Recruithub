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
        Page<Long> ids = offers.findPublicOfferIds(normalize(query),
                PageRequest.of(page, size, sort.toSpringSort()));
        if (ids.isEmpty()) {
            return new PublicOfferPageResponse(List.of(), page, size, ids.getTotalElements(),
                    ids.getTotalPages(), ids.hasNext());
        }

        Map<Long, Offer> offersById = offers.findWithSkillsByIdIn(ids.getContent()).stream()
                .collect(Collectors.toMap(Offer::getId, Function.identity()));
        List<PublicOfferResponse> content = ids.getContent().stream()
                .map(offersById::get)
                .map(this::toPublicOffer)
                .toList();
        return new PublicOfferPageResponse(content, page, size, ids.getTotalElements(),
                ids.getTotalPages(), ids.hasNext());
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
}
