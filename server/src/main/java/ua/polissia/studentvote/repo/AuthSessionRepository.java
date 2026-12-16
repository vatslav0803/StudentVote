package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.AuthSession;

public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
}
