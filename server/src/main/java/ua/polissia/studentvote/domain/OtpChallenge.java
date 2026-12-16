package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Одноразовий код підтвердження пошти. Зберігається лише хеш коду. */
@Entity
@Table(name = "otp_challenges")
public class OtpChallenge {
    @Id
    private String id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "code_hash", nullable = false)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    private int attempts;
    private boolean used;

    protected OtpChallenge() {
    }

    public OtpChallenge(String id, Long studentId, String codeHash, Instant expiresAt) {
        this.id = id;
        this.studentId = studentId;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    public String getId() { return id; }
    public Long getStudentId() { return studentId; }
    public String getCodeHash() { return codeHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public boolean isUsed() { return used; }
    public void registerAttempt() { attempts++; }
    public void markUsed() { used = true; }
}
