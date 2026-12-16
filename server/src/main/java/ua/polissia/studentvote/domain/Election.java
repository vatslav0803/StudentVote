package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "elections")
public class Election {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ElectionStatus status = ElectionStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "counting_rule", nullable = false)
    private CountingRule countingRule = CountingRule.PLURALITY;

    @Column(name = "results_published", nullable = false)
    private boolean resultsPublished;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Election() {
    }

    public Election(String title, String description, Instant startsAt, Instant endsAt) {
        this.title = title;
        this.description = description;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public ElectionPhase phase(Instant now) {
        if (status == ElectionStatus.DRAFT) return ElectionPhase.DRAFT;
        if (now.isBefore(startsAt)) return ElectionPhase.UPCOMING;
        if (now.isBefore(endsAt)) return ElectionPhase.ACTIVE;
        return ElectionPhase.FINISHED;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public ElectionStatus getStatus() { return status; }
    public void setStatus(ElectionStatus status) { this.status = status; }
    public CountingRule getCountingRule() { return countingRule; }
    public boolean isResultsPublished() { return resultsPublished; }
    public void setResultsPublished(boolean resultsPublished) { this.resultsPublished = resultsPublished; }
}
