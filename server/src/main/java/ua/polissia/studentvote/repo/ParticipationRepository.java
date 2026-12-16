package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.Participation;

import java.util.List;

public interface ParticipationRepository extends JpaRepository<Participation, Participation.Key> {
    boolean existsByElectionIdAndStudentId(Long electionId, Long studentId);
    long countByElectionId(Long electionId);
    List<Participation> findByStudentIdOrderByVotedAtDesc(Long studentId);
}
