package tn.iit.recruithub.interview.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.iit.recruithub.interview.model.Interview;

public interface InterviewRepository extends JpaRepository<Interview, Long> {
    List<Interview> findByCandidateEmailIgnoreCaseOrRecruiterEmailIgnoreCaseOrderByStartsAtAsc(
            String candidateEmail, String recruiterEmail);
}
