package ua.polissia.studentvote.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.domain.*;
import ua.polissia.studentvote.repo.*;
import ua.polissia.studentvote.security.CurrentUser;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

/** Модуль виборів: перегляд для студентів і керування для адміністратора. */
@Service
public class ElectionService {
    private final ElectionRepository elections;
    private final CandidateRepository candidates;
    private final VoterRegistryRepository registry;
    private final ParticipationRepository participations;
    private final StudentRepository students;
    private final AuditService audit;
    private final Clock clock;

    public ElectionService(ElectionRepository elections, CandidateRepository candidates, VoterRegistryRepository registry,
                           ParticipationRepository participations, StudentRepository students,
                           AuditService audit, Clock clock) {
        this.elections = elections;
        this.candidates = candidates;
        this.registry = registry;
        this.participations = participations;
        this.students = students;
        this.audit = audit;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ моделі відповіді
    public record ElectionSummary(Long id, String title, String description, Instant startsAt, Instant endsAt,
                                  ElectionPhase phase, boolean eligible, boolean voted, boolean resultsPublished,
                                  long candidatesCount) {
    }

    public record CandidateView(Long id, String fullName, String program, boolean linkedToStudent) {
    }

    public record ElectionDetails(ElectionSummary summary, List<CandidateView> candidates) {
    }

    public record RegistryInfo(long size, List<String> emails) {
    }

    // ------------------------------------------------------------------ перегляд
    @Transactional(readOnly = true)
    public List<ElectionSummary> listFor(CurrentUser user) {
        List<Election> list = user.has(Role.ADMIN)
                ? elections.findAllByOrderByStartsAtDesc()
                : elections.findByStatusOrderByStartsAtDesc(ElectionStatus.OPEN);
        return list.stream().map(e -> summary(e, user)).toList();
    }

    @Transactional(readOnly = true)
    public ElectionDetails details(CurrentUser user, Long id) {
        Election e = visible(user, id);
        List<CandidateView> cs = candidates.findByElectionIdOrderBySortOrderAscIdAsc(id).stream()
                .map(c -> new CandidateView(c.getId(), c.getFullName(), c.getProgram(), c.getStudentId() != null))
                .toList();
        return new ElectionDetails(summary(e, user), cs);
    }

    public Election visible(CurrentUser user, Long id) {
        Election e = elections.findById(id).orElseThrow(() -> ApiException.notFound("Голосування не знайдено"));
        if (e.getStatus() == ElectionStatus.DRAFT && !user.has(Role.ADMIN)) {
            throw ApiException.notFound("Голосування не знайдено");
        }
        return e;
    }

    private ElectionSummary summary(Election e, CurrentUser user) {
        Instant now = Instant.now(clock);
        return new ElectionSummary(e.getId(), e.getTitle(), e.getDescription(), e.getStartsAt(), e.getEndsAt(),
                e.phase(now),
                registry.existsByElectionIdAndStudentId(e.getId(), user.id()),
                participations.existsByElectionIdAndStudentId(e.getId(), user.id()),
                e.isResultsPublished(),
                candidates.countByElectionId(e.getId()));
    }

    // ------------------------------------------------------------------ адміністрування
    @Transactional
    public Election create(CurrentUser admin, String title, String description, Instant startsAt, Instant endsAt) {
        validateDates(startsAt, endsAt);
        Election e = elections.save(new Election(title.trim(), description, startsAt, endsAt));
        audit.log(admin.email(), "ELECTION_CREATE", "id=" + e.getId() + "; title=" + e.getTitle());
        return e;
    }

    @Transactional
    public Election update(CurrentUser admin, Long id, String title, String description, Instant startsAt, Instant endsAt) {
        Election e = editable(id);
        validateDates(startsAt, endsAt);
        e.setTitle(title.trim());
        e.setDescription(description);
        e.setStartsAt(startsAt);
        e.setEndsAt(endsAt);
        audit.log(admin.email(), "ELECTION_UPDATE", "id=" + id + "; starts=" + startsAt + "; ends=" + endsAt);
        return e;
    }

    @Transactional
    public Candidate addCandidate(CurrentUser admin, Long electionId, String fullName, String program, String studentEmail) {
        editable(electionId);
        Long studentId = null;
        if (studentEmail != null && !studentEmail.isBlank()) {
            Student s = students.findByEmailIgnoreCase(studentEmail.trim())
                    .orElseThrow(() -> ApiException.notFound("Студента з такою поштою не знайдено"));
            studentId = s.getId();
            s.getRoles().add(Role.CANDIDATE);
        }
        int order = (int) candidates.countByElectionId(electionId) + 1;
        Candidate c = candidates.save(new Candidate(electionId, fullName.trim(), program, studentId, order));
        audit.log(admin.email(), "CANDIDATE_ADD", "election=" + electionId + "; candidate=" + c.getId() + "; " + c.getFullName());
        return c;
    }

    @Transactional
    public void removeCandidate(CurrentUser admin, Long electionId, Long candidateId) {
        editable(electionId);
        Candidate c = candidates.findById(candidateId)
                .filter(x -> x.getElectionId().equals(electionId))
                .orElseThrow(() -> ApiException.notFound("Кандидата не знайдено"));
        candidates.delete(c);
        audit.log(admin.email(), "CANDIDATE_REMOVE", "election=" + electionId + "; candidate=" + candidateId);
    }

    /** Додає студентів до реєстру виборців за списком пошт або всіх активних студентів. */
    @Transactional
    public RegistryInfo addToRegistry(CurrentUser admin, Long electionId, List<String> emails, boolean allActive) {
        editable(electionId);
        List<Student> toAdd = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        if (allActive) {
            toAdd.addAll(students.findByActiveTrue());
        } else if (emails != null) {
            for (String raw : emails) {
                if (raw == null || raw.isBlank()) continue;
                students.findByEmailIgnoreCase(raw.trim()).ifPresentOrElse(toAdd::add, () -> unknown.add(raw.trim()));
            }
        }
        if (!unknown.isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_STUDENTS", "Не знайдено в реєстрі університету: " + String.join(", ", unknown));
        }
        int added = 0;
        for (Student s : toAdd) {
            if (!s.isActive()) continue;
            if (!registry.existsByElectionIdAndStudentId(electionId, s.getId())) {
                registry.save(new VoterRegistryEntry(electionId, s.getId()));
                added++;
            }
        }
        audit.log(admin.email(), "REGISTRY_ADD", "election=" + electionId + "; added=" + added);
        return registryInfo(electionId);
    }

    @Transactional(readOnly = true)
    public RegistryInfo registryInfo(Long electionId) {
        List<String> emails = registry.findByElectionId(electionId).stream()
                .map(r -> students.findById(r.getStudentId()).map(Student::getEmail).orElse("?"))
                .sorted().toList();
        return new RegistryInfo(emails.size(), emails);
    }

    /** Оприлюднює чернетку: голосування стає видимим і почнеться в запланований час. */
    @Transactional
    public Election open(CurrentUser admin, Long id) {
        Election e = editable(id);
        if (candidates.countByElectionId(id) < 2) {
            throw ApiException.badRequest("NOT_ENOUGH_CANDIDATES", "Потрібно щонайменше два кандидати або варіанти відповіді");
        }
        if (registry.countByElectionId(id) == 0) {
            throw ApiException.badRequest("EMPTY_REGISTRY", "Реєстр виборців порожній");
        }
        e.setStatus(ElectionStatus.OPEN);
        audit.log(admin.email(), "ELECTION_OPEN", "id=" + id);
        return e;
    }

    /** Достроково завершує активне голосування. */
    @Transactional
    public Election close(CurrentUser admin, Long id) {
        Election e = elections.findById(id).orElseThrow(() -> ApiException.notFound("Голосування не знайдено"));
        if (e.phase(Instant.now(clock)) != ElectionPhase.ACTIVE) {
            throw ApiException.conflict("NOT_ACTIVE", "Завершити можна лише активне голосування");
        }
        // Округлення вниз до мілісекунд, щоб збережене значення гарантовано не перевищило поточний час.
        e.setEndsAt(Instant.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        audit.log(admin.email(), "ELECTION_CLOSE", "id=" + id);
        return e;
    }

    @Transactional
    public Election publishResults(CurrentUser admin, Long id) {
        Election e = elections.findById(id).orElseThrow(() -> ApiException.notFound("Голосування не знайдено"));
        if (e.phase(Instant.now(clock)) != ElectionPhase.FINISHED) {
            throw ApiException.conflict("NOT_FINISHED", "Оприлюднити результати можна лише після завершення голосування");
        }
        e.setResultsPublished(true);
        audit.log(admin.email(), "RESULTS_PUBLISH", "id=" + id);
        return e;
    }

    @Transactional
    public void setRoles(CurrentUser admin, String email, Set<Role> roles) {
        Student s = students.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Студента не знайдено"));
        s.getRoles().clear();
        s.getRoles().add(Role.STUDENT);
        s.getRoles().addAll(roles);
        audit.log(admin.email(), "ROLES_SET", email + " -> " + s.getRoles());
    }

    // ------------------------------------------------------------------ кандидат
    @Transactional(readOnly = true)
    public List<CandidateView> myCandidacies(CurrentUser user) {
        return candidates.findByStudentId(user.id()).stream()
                .map(c -> new CandidateView(c.getId(), c.getFullName(), c.getProgram(), true)).toList();
    }

    @Transactional
    public CandidateView updateOwnProgram(CurrentUser user, Long candidateId, String program) {
        Candidate c = candidates.findById(candidateId)
                .filter(x -> user.id().equals(x.getStudentId()))
                .orElseThrow(() -> ApiException.forbidden("NOT_OWNER", "Можна змінювати лише власну кандидатуру"));
        Election e = elections.findById(c.getElectionId()).orElseThrow();
        if (e.phase(Instant.now(clock)) == ElectionPhase.ACTIVE || e.phase(Instant.now(clock)) == ElectionPhase.FINISHED) {
            throw ApiException.conflict("ELECTION_STARTED", "Програму не можна змінювати після початку голосування");
        }
        c.setProgram(program);
        audit.log(user.email(), "CANDIDATE_PROGRAM_UPDATE", "candidate=" + candidateId);
        return new CandidateView(c.getId(), c.getFullName(), c.getProgram(), true);
    }

    // ------------------------------------------------------------------ допоміжне
    private Election editable(Long id) {
        Election e = elections.findById(id).orElseThrow(() -> ApiException.notFound("Голосування не знайдено"));
        ElectionPhase phase = e.phase(Instant.now(clock));
        if (phase == ElectionPhase.ACTIVE || phase == ElectionPhase.FINISHED) {
            throw ApiException.conflict("ELECTION_STARTED", "Голосування вже розпочалося, змінювати його не можна");
        }
        return e;
    }

    private void validateDates(Instant startsAt, Instant endsAt) {
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            throw ApiException.badRequest("BAD_DATES", "Дата завершення має бути пізнішою за дату початку");
        }
    }
}
