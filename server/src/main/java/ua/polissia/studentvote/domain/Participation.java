package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Факт участі студента в голосуванні (без змісту голосу).
 * Первинний ключ (election_id, student_id) не дозволяє проголосувати двічі.
 */
@Entity
@Table(name = "participations")
@IdClass(Participation.Key.class)
public class Participation implements Persistable<Participation.Key> {
    @Id
    @Column(name = "election_id")
    private Long electionId;

    @Id
    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "voted_at", nullable = false)
    private Instant votedAt;

    protected Participation() {
    }

    public Participation(Long electionId, Long studentId, Instant votedAt) {
        this.electionId = electionId;
        this.studentId = studentId;
        this.votedAt = votedAt;
    }

    /**
     * Запис участі завжди новий: Spring Data викликає persist (INSERT), а не merge.
     * Інакше паралельний запит міг би «оновити» вже наявний рядок замість помилки унікальності.
     */
    @Override
    public boolean isNew() { return true; }

    @Override
    public Key getId() { return new Key(electionId, studentId); }

    public Long getElectionId() { return electionId; }
    public Long getStudentId() { return studentId; }
    public Instant getVotedAt() { return votedAt; }

    public static class Key implements Serializable {
        private Long electionId;
        private Long studentId;

        public Key() {
        }

        public Key(Long electionId, Long studentId) {
            this.electionId = electionId;
            this.studentId = studentId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(electionId, k.electionId) && Objects.equals(studentId, k.studentId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(electionId, studentId);
        }
    }
}
