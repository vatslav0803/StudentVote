package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.VoterRegistryEntry;

import java.util.List;

public interface VoterRegistryRepository extends JpaRepository<VoterRegistryEntry, VoterRegistryEntry.Key> {
    boolean existsByElectionIdAndStudentId(Long electionId, Long studentId);
    long countByElectionId(Long electionId);
    List<VoterRegistryEntry> findByElectionId(Long electionId);
    List<VoterRegistryEntry> findByStudentId(Long studentId);
}
