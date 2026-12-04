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

    @Query("select distinct o from Offer o left join fetch o.requiredSkills where o.id in :ids")
    List<Offer> findWithSkillsByIdIn(@Param("ids") Collection<Long> ids);
}
