package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.polissia.studentvote.domain.IdentityLink;
import ua.polissia.studentvote.domain.IdentityProviderType;

import java.util.List;
import java.util.Optional;

public interface IdentityLinkRepository extends JpaRepository<IdentityLink, Long> {
    Optional<IdentityLink> findByProviderAndSubject(IdentityProviderType provider, String subject);
    List<IdentityLink> findByStudentId(Long studentId);
    List<IdentityLink> findByProvider(IdentityProviderType provider);
}
