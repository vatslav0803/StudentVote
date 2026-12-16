package ua.polissia.studentvote.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "candidates")
public class Candidate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "election_id", nullable = false)
    private Long electionId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String program;

    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected Candidate() {
    }

    public Candidate(Long electionId, String fullName, String program, Long studentId, int sortOrder) {
        this.electionId = electionId;
        this.fullName = fullName;
        this.program = program;
        this.studentId = studentId;
        this.sortOrder = sortOrder;
    }

    public Long getId() { return id; }
    public Long getElectionId() { return electionId; }
    public String getFullName() { return fullName; }
    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }
    public Long getStudentId() { return studentId; }
    public int getSortOrder() { return sortOrder; }
}
