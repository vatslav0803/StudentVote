package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.OtpChallenge;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, String> {
}
