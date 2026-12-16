package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.Election;
import ua.polissia.studentvote.domain.ElectionStatus;

import java.util.List;

public interface ElectionRepository extends JpaRepository<Election, Long> {
    List<Election> findByStatusOrderByStartsAtDesc(ElectionStatus status);
    List<Election> findAllByOrderByStartsAtDesc();
}
