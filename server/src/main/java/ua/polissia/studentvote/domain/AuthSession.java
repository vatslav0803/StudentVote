package ua.polissia.studentvote.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Сесія користувача. У БД зберігається SHA-256 токена, а не сам токен. */
@Entity
@Table(name = "auth_sessions")
public class AuthSession {
    @Id
    @Column(name = "token_hash")
    private String tokenHash;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IdentityProviderType provider;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected AuthSession() {
    }

    public AuthSession(String tokenHash, Long studentId, IdentityProviderType provider, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.studentId = studentId;
        this.provider = provider;
        this.expiresAt = expiresAt;
    }

    public String getTokenHash() { return tokenHash; }
    public Long getStudentId() { return studentId; }
    public IdentityProviderType getProvider() { return provider; }
    public Instant getExpiresAt() { return expiresAt; }
}
