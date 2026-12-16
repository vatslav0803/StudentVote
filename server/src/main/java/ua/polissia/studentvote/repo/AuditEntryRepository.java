package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.AuditEntry;

import java.util.List;
import java.util.Optional;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {
    Optional<AuditEntry> findTopByOrderByIdDesc();
    List<AuditEntry> findAllByOrderByIdAsc();
}
