package tn.iit.recruithub.recruitment.dto;

import java.util.List;

public record PublicOfferResponse(
        Long id,
        String title,
        String description,
        List<String> requiredSkills,
        Integer requiredExperienceYears
) {
}
