package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

/** Запис реєстру виборців: студент має право голосу в цьому голосуванні. */
@Entity
@Table(name = "voter_registry")
@IdClass(VoterRegistryEntry.Key.class)
public class VoterRegistryEntry {
    @Id
    @Column(name = "election_id")
    private Long electionId;

    @Id
    @Column(name = "student_id")
    private Long studentId;

    protected VoterRegistryEntry() {
    }

    public VoterRegistryEntry(Long electionId, Long studentId) {
        this.electionId = electionId;
        this.studentId = studentId;
    }

    public Long getElectionId() { return electionId; }
    public Long getStudentId() { return studentId; }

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
