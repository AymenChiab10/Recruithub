package tn.iit.recruithub.recruitment.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.iit.recruithub.recruitment.model.NewsPost;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;
import tn.iit.recruithub.recruitment.model.NewsPost.Status;

public interface NewsPostRepository extends JpaRepository<NewsPost, Long> {
    boolean existsByTitle(String title);
    @Query(value = "select n from NewsPost n where n.status = :published "
            + "and (:category is null or n.category = :category) "
            + "and (:query is null or lower(n.title) like lower(concat('%', :query, '%')) "
            + "or lower(n.summary) like lower(concat('%', :query, '%'))) ",
            countQuery = "select count(n.id) from NewsPost n where n.status = :published "
                    + "and (:category is null or n.category = :category) "
                    + "and (:query is null or lower(n.title) like lower(concat('%', :query, '%')) "
                    + "or lower(n.summary) like lower(concat('%', :query, '%'))) ")
    Page<NewsPost> findPublished(@Param("published") Status published,
                                @Param("category") Category category,
                                @Param("query") String query,
                                Pageable pageable);

    Optional<NewsPost> findByIdAndStatus(Long id, Status status);

    @Query("select n from NewsPost n where (:status is null or n.status = :status) "
            + "and (:category is null or n.category = :category) "
            + "and (:admin = true or n.authorId = :authorId) order by n.updatedAt desc")
    List<NewsPost> findForManagement(@Param("status") Status status,
                                     @Param("category") Category category,
                                     @Param("admin") boolean admin,
                                     @Param("authorId") String authorId);
}
