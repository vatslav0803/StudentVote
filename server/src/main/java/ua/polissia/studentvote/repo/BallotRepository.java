package ua.polissia.studentvote.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ua.polissia.studentvote.domain.Ballot;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BallotRepository extends JpaRepository<Ballot, UUID> {
    long countByElectionId(Long electionId);

    Optional<Ballot> findByReceiptHash(String receiptHash);

    /** Підсумки: [candidateId, кількість голосів]. */
    @Query("select b.candidateId, count(b) from Ballot b where b.electionId = :electionId group by b.candidateId")
    List<Object[]> countVotesByCandidate(Long electionId);

    /** Для контрольної суми протоколу: усі бюлетені голосування у фіксованому порядку. */
    @Query("select b from Ballot b where b.electionId = :electionId order by b.receiptHash")
    List<Ballot> findForChecksum(Long electionId);
}
