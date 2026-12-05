package tn.iit.recruithub.recruitment.dto;

import java.util.List;

public record PublicOfferFacetsResponse(List<SkillFacet> skills, List<ExperienceFacet> experience) {
    public record SkillFacet(String skill, long count) { }
    public record ExperienceFacet(String range, long count) { }
}
