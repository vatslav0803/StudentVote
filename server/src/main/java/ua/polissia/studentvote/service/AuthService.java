package ua.polissia.studentvote.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.config.AppProperties;
import ua.polissia.studentvote.domain.*;
import ua.polissia.studentvote.repo.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Автентифікація. Підтримуються:
 * <ul>
 *   <li>університетська пошта + одноразовий код (OTP);</li>
 *   <li>демонстраційні імітатори Дії та BankID (лише в demo-mode, позначаються як DEMO).</li>
 * </ul>
 * Для реальної інтеграції з Дія.Підписом / BankID НБУ потрібно додати реалізацію через OpenID Connect
 * уповноваженого постачальника, яка так само повертає subject і шукає його в identity_links.
 */
@Service
public class AuthService {
    private final StudentRepository students;
    private final IdentityLinkRepository links;
    private final OtpChallengeRepository otps;
    private final AuthSessionRepository sessions;
    private final MailService mail;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;

    public AuthService(StudentRepository students, IdentityLinkRepository links, OtpChallengeRepository otps,
                       AuthSessionRepository sessions, MailService mail, AuditService audit,
                       AppProperties props, Clock clock) {
        this.students = students;
        this.links = links;
        this.otps = otps;
        this.sessions = sessions;
        this.mail = mail;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
    }

    public record EmailChallenge(String challengeId, int expiresInSeconds, String demoCode) {
    }

    public record LoginResult(String token, Student student, IdentityProviderType provider) {
    }

    @Transactional
    public EmailChallenge requestEmailCode(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!email.matches("^[a-z0-9._%+-]+@[a-z0-9.-]+$")) {
            throw ApiException.badRequest("INVALID_EMAIL", "Некоректна адреса електронної пошти");
        }
        String domain = email.substring(email.indexOf('@') + 1);
        if (!domain.equals(props.allowedEmailDomain())) {
            throw ApiException.badRequest("DOMAIN_NOT_ALLOWED",
                    "Вхід дозволено лише з університетської пошти @" + props.allowedEmailDomain());
        }
        Student student = students.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Адресу не знайдено в реєстрі здобувачів освіти університету"));

        String code = Hashing.randomOtp();
        String id = UUID.randomUUID().toString();
        Instant expires = Instant.now(clock).plus(Duration.ofMinutes(props.otpTtlMinutes()));
        otps.save(new OtpChallenge(id, student.getId(), Hashing.sha256(id + ":" + code), expires));
        mail.send(email, "StudentVote: код входу", "Ваш код для входу: " + code
                + ". Код дійсний " + props.otpTtlMinutes() + " хв. Нікому його не повідомляйте.");
        return new EmailChallenge(id, props.otpTtlMinutes() * 60, props.demoMode() ? code : null);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResult verifyEmailCode(String challengeId, String code) {
        OtpChallenge ch = otps.findById(challengeId == null ? "" : challengeId)
                .orElseThrow(() -> ApiException.badRequest("CHALLENGE_NOT_FOUND", "Запит на вхід не знайдено, отримайте новий код"));
        if (ch.isUsed() || Instant.now(clock).isAfter(ch.getExpiresAt())) {
            throw ApiException.badRequest("CODE_EXPIRED", "Строк дії коду минув, отримайте новий код");
        }
        if (ch.getAttempts() >= props.otpMaxAttempts()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                    "Перевищено кількість спроб, отримайте новий код");
        }
        ch.registerAttempt();
        String expected = ch.getCodeHash();
        String actual = Hashing.sha256(challengeId + ":" + (code == null ? "" : code.trim()));
        if (!Hashing.constantTimeEquals(expected, actual)) {
            otps.save(ch);
            throw ApiException.badRequest("WRONG_CODE", "Невірний код підтвердження");
        }
        ch.markUsed();
        otps.save(ch);
        Student student = students.findById(ch.getStudentId()).orElseThrow();
        ensureLink(student.getId(), IdentityProviderType.EMAIL, student.getEmail());
        return createSession(student, IdentityProviderType.EMAIL);
    }

    /** Вхід через демонстраційний імітатор Дії або BankID. */
    @Transactional
    public LoginResult demoLogin(IdentityProviderType provider, String subject) {
        if (!props.demoMode()) {
            throw ApiException.forbidden("DEMO_DISABLED", "Демонстраційний вхід вимкнено");
        }
        if (provider == IdentityProviderType.EMAIL) {
            throw ApiException.badRequest("BAD_PROVIDER", "Для входу через пошту використовуйте код підтвердження");
        }
        IdentityLink link = links.findByProviderAndSubject(provider, subject == null ? "" : subject)
                .orElseThrow(() -> ApiException.notFound("Особу не прив'язано до профілю студента"));
        Student student = students.findById(link.getStudentId()).orElseThrow();
        return createSession(student, provider);
    }

    /** Перелік тестових осіб у демонстраційному імітаторі (замість реального вікна Дії/BankID). */
    @Transactional(readOnly = true)
    public List<DemoIdentity> demoIdentities(IdentityProviderType provider) {
        if (!props.demoMode()) {
            throw ApiException.forbidden("DEMO_DISABLED", "Демонстраційний вхід вимкнено");
        }
        return links.findByProvider(provider).stream()
                .map(l -> {
                    Student s = students.findById(l.getStudentId()).orElseThrow();
                    return new DemoIdentity(l.getSubject(), s.getFullName());
                })
                .toList();
    }

    public record DemoIdentity(String subject, String displayName) {
    }

    @Transactional(readOnly = true)
    public Optional<Session> resolve(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        return sessions.findById(Hashing.sha256(token))
                .filter(s -> Instant.now(clock).isBefore(s.getExpiresAt()))
                .flatMap(s -> students.findById(s.getStudentId()).map(st -> new Session(st, s.getProvider())));
    }

    public record Session(Student student, IdentityProviderType provider) {
    }

    @Transactional
    public void logout(String token) {
        if (token != null) sessions.deleteById(Hashing.sha256(token));
    }

    private LoginResult createSession(Student student, IdentityProviderType provider) {
        String token = Hashing.randomToken();
        Instant expires = Instant.now(clock).plus(Duration.ofHours(props.sessionTtlHours()));
        sessions.save(new AuthSession(Hashing.sha256(token), student.getId(), provider, expires));
        // Мінімізація даних: у журнал потрапляють лише входи службових ролей.
        if (student.hasRole(Role.ADMIN) || student.hasRole(Role.COMMISSION)) {
            audit.log(student.getEmail(), "LOGIN", "provider=" + provider);
        }
        return new LoginResult(token, student, provider);
    }

    private void ensureLink(Long studentId, IdentityProviderType provider, String subject) {
        if (links.findByProviderAndSubject(provider, subject).isEmpty()) {
            links.save(new IdentityLink(studentId, provider, subject));
        }
    }
}
