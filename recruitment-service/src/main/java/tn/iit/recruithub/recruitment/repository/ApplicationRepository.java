package tn.iit.recruithub.recruitment.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.iit.recruithub.recruitment.model.JobApplication;

import java.util.List;
import tn.iit.recruithub.recruitment.model.JobApplication.ApplicationStatus;

public interface ApplicationRepository extends JpaRepository<JobApplication, Long> {
    List<JobApplication> findByOfferId(Long offerId);
    Optional<JobApplication> findByCandidateIdAndOfferId(Long candidateId, Long offerId);
    List<JobApplication> findByStatusIn(List<ApplicationStatus> statuses);
    List<JobApplication> findByStatusAndSubmittedAtBefore(ApplicationStatus status, Instant cutoff);
    long countByStatus(ApplicationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from JobApplication application where application.id = :id")
    Optional<JobApplication> findByIdForProcessing(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from JobApplication application where application.id = :id")
    Optional<JobApplication> findByIdForDecision(@Param("id") Long id);
}
