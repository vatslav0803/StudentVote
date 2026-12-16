package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.Candidate;

import java.util.List;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {
    List<Candidate> findByElectionIdOrderBySortOrderAscIdAsc(Long electionId);
    List<Candidate> findByStudentId(Long studentId);
    long countByElectionId(Long electionId);
}
