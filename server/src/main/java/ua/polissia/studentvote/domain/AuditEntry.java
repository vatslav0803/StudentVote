package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Запис журналу аудиту. hash = SHA-256(prev_hash | час | актор | дія | деталі). */
@Entity
@Table(name = "audit_log")
public class AuditEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private String actor;

    @Column(nullable = false)
    private String action;

    private String details;

    @Column(name = "prev_hash", nullable = false)
    private String prevHash;

    @Column(nullable = false)
    private String hash;

    protected AuditEntry() {
    }

    public AuditEntry(Instant createdAt, String actor, String action, String details, String prevHash, String hash) {
        this.createdAt = createdAt;
        this.actor = actor;
        this.action = action;
        this.details = details;
        this.prevHash = prevHash;
        this.hash = hash;
    }

    public Long getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public String getActor() { return actor; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public String getPrevHash() { return prevHash; }
    public String getHash() { return hash; }
}
