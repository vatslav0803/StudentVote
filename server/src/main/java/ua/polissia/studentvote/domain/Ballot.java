package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;
import java.util.UUID;

/**
 * Таємний бюлетень: лише голосування, кандидат і хеш квитанції.
 * Немає посилання на студента і часу подання, тому зв'язати вибір з особою за даними БД неможливо.
 */
@Entity
@Table(name = "ballots")
public class Ballot implements Persistable<UUID> {
    @Id
    private UUID id;

    @Column(name = "election_id", nullable = false)
    private Long electionId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "receipt_hash", nullable = false, unique = true)
    private String receiptHash;

    protected Ballot() {
    }

    public Ballot(Long electionId, Long candidateId, String receiptHash) {
        this.id = UUID.randomUUID();
        this.electionId = electionId;
        this.candidateId = candidateId;
        this.receiptHash = receiptHash;
    }

    @Override
    public UUID getId() { return id; }

    /** Бюлетень лише додається, ніколи не оновлюється. */
    @Override
    public boolean isNew() { return true; }
    public Long getElectionId() { return electionId; }
    public Long getCandidateId() { return candidateId; }
    public String getReceiptHash() { return receiptHash; }
}
