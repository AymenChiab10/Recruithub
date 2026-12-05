package tn.iit.recruithub.recruitment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import tn.iit.recruithub.recruitment.model.Offer;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    @Query(value = "select o.id from Offer o where (:query is null "
            + "or lower(o.title) like lower(concat('%', :query, '%')) "
            + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill "
            + "where o2.id = o.id and lower(skill) like lower(concat('%', :query, '%'))))",
            countQuery = "select count(o.id) from Offer o where (:query is null "
                    + "or lower(o.title) like lower(concat('%', :query, '%')) "
                    + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill "
                    + "where o2.id = o.id and lower(skill) like lower(concat('%', :query, '%'))))")
    Page<Long> findPublicOfferIds(@Param("query") String query, Pageable pageable);

    @Query(value = "select o.id from Offer o where (:query is null or lower(o.title) like lower(concat('%', :query, '%')) "
            + "or lower(coalesce(o.description, '')) like lower(concat('%', :query, '%')) "
            + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill where o2.id=o.id "
            + "and lower(skill) like lower(concat('%', :query, '%')))) "
            + "and (:skillCount = 0 or (select count(distinct lower(skill)) from Offer o2 join o2.requiredSkills skill "
            + "where o2.id=o.id and lower(skill) in :skills) = :skillCount) "
            + "and (:minExperience is null or o.requiredExperienceYears >= :minExperience) "
            + "and (:maxExperience is null or o.requiredExperienceYears <= :maxExperience)",
            countQuery = "select count(o.id) from Offer o where (:query is null or lower(o.title) like lower(concat('%', :query, '%')) "
                    + "or lower(coalesce(o.description, '')) like lower(concat('%', :query, '%')) "
                    + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill where o2.id=o.id "
                    + "and lower(skill) like lower(concat('%', :query, '%')))) "
                    + "and (:skillCount = 0 or (select count(distinct lower(skill)) from Offer o2 join o2.requiredSkills skill "
                    + "where o2.id=o.id and lower(skill) in :skills) = :skillCount) "
                    + "and (:minExperience is null or o.requiredExperienceYears >= :minExperience) "
                    + "and (:maxExperience is null or o.requiredExperienceYears <= :maxExperience)")
    Page<Long> findFilteredOfferIds(@Param("query") String query, @Param("skills") List<String> skills,
                                    @Param("skillCount") int skillCount,
                                    @Param("minExperience") Integer minExperience,
                                    @Param("maxExperience") Integer maxExperience, Pageable pageable);

    @Query(value = "select o.id from Offer o where (:query is null or lower(o.title) like lower(concat('%', :query, '%')) "
            + "or lower(coalesce(o.description, '')) like lower(concat('%', :query, '%')) "
            + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill where o2.id=o.id "
            + "and lower(skill) like lower(concat('%', :query, '%')))) "
            + "and (:skillCount = 0 or (select count(distinct lower(skill)) from Offer o2 join o2.requiredSkills skill "
            + "where o2.id=o.id and lower(skill) in :skills) = :skillCount) "
            + "and (:minExperience is null or o.requiredExperienceYears >= :minExperience) "
            + "and (:maxExperience is null or o.requiredExperienceYears <= :maxExperience) "
            + "order by case when lower(o.title) = lower(:query) then 0 "
            + "when lower(o.title) like lower(concat(:query, '%')) then 1 "
            + "when lower(coalesce(o.description, '')) like lower(concat('%', :query, '%')) then 2 else 3 end, o.id desc",
            countQuery = "select count(o.id) from Offer o where (:query is null or lower(o.title) like lower(concat('%', :query, '%')) "
                    + "or lower(coalesce(o.description, '')) like lower(concat('%', :query, '%')) "
                    + "or exists (select o2.id from Offer o2 join o2.requiredSkills skill where o2.id=o.id "
                    + "and lower(skill) like lower(concat('%', :query, '%')))) "
                    + "and (:skillCount = 0 or (select count(distinct lower(skill)) from Offer o2 join o2.requiredSkills skill "
                    + "where o2.id=o.id and lower(skill) in :skills) = :skillCount) "
                    + "and (:minExperience is null or o.requiredExperienceYears >= :minExperience) "
                    + "and (:maxExperience is null or o.requiredExperienceYears <= :maxExperience)")
    Page<Long> findRelevantOfferIds(@Param("query") String query, @Param("skills") List<String> skills,
                                    @Param("skillCount") int skillCount,
                                    @Param("minExperience") Integer minExperience,
                                    @Param("maxExperience") Integer maxExperience, Pageable pageable);

    @Query(value = "select lower(s.skill) as skill, count(distinct s.offer_id) as offer_count from offer_required_skills s "
            + "group by lower(s.skill) order by offer_count desc, lower(s.skill) asc limit 30", nativeQuery = true)
    List<Object[]> findPopularSkillFacets();

    @Query(value = "select count(case when required_experience_years between 0 and 1 then 1 end), "
            + "count(case when required_experience_years between 2 and 4 then 1 end), "
            + "count(case when required_experience_years >= 5 then 1 end), "
            + "count(case when required_experience_years is null then 1 end) from offers", nativeQuery = true)
    Object[] countExperienceFacets();

    @Query(value = "select s.offer_id from offer_required_skills s where lower(s.skill) in "
            + "(select lower(s2.skill) from offer_required_skills s2 where s2.offer_id = :offerId) "
            + "and s.offer_id <> :offerId group by s.offer_id order by count(distinct lower(s.skill)) desc, s.offer_id desc",
            nativeQuery = true)
    List<Long> findSimilarOfferIds(@Param("offerId") long offerId, Pageable pageable);


    @Query("select distinct o from Offer o left join fetch o.requiredSkills where o.id in :ids")
    List<Offer> findWithSkillsByIdIn(@Param("ids") Collection<Long> ids);
}
