package ua.polissia.studentvote.domain;

import jakarta.persistence.*;

/** Прив'язка зовнішньої ідентичності (пошта, Дія, BankID) до єдиного профілю студента. */
@Entity
@Table(name = "identity_links")
public class IdentityLink {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IdentityProviderType provider;

    @Column(nullable = false)
    private String subject;

    protected IdentityLink() {
    }

    public IdentityLink(Long studentId, IdentityProviderType provider, String subject) {
        this.studentId = studentId;
        this.provider = provider;
        this.subject = subject;
    }

    public Long getStudentId() { return studentId; }
    public IdentityProviderType getProvider() { return provider; }
    public String getSubject() { return subject; }
}
