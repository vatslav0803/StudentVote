package ua.polissia.studentvote.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.domain.*;
import ua.polissia.studentvote.repo.*;
import ua.polissia.studentvote.security.CurrentUser;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Механізм голосування.
 * <p>В одній транзакції записуються два НЕЗВ'ЯЗАНІ рядки:
 * participations (хто проголосував) і ballots (за кого, без посилання на особу).
 * Первинний ключ participations(election_id, student_id) гарантує «один виборець — один голос»
 * навіть при одночасних запитах: другий INSERT порушить обмеження і транзакцію буде відкочено.</p>
 */
@Service
public class VotingService {
    private final ElectionRepository elections;
    private final CandidateRepository candidates;
    private final VoterRegistryRepository registry;
    private final ParticipationRepository participations;
    private final BallotRepository ballots;
    private final StudentRepository students;
    private final Clock clock;

    public VotingService(ElectionRepository elections, CandidateRepository candidates, VoterRegistryRepository registry,
                         ParticipationRepository participations, BallotRepository ballots, StudentRepository students,
                         Clock clock) {
        this.elections = elections;
        this.candidates = candidates;
        this.registry = registry;
        this.participations = participations;
        this.ballots = ballots;
        this.students = students;
        this.clock = clock;
    }

    public record VoteReceipt(String receipt, String message) {
    }

    public record ReceiptCheck(boolean counted, String electionTitle) {
    }

    @Transactional
    public VoteReceipt vote(CurrentUser user, Long electionId, Long candidateId) {
        Election e = elections.findById(electionId).orElseThrow(() -> ApiException.notFound("Голосування не знайдено"));
        Instant now = Instant.now(clock);
        ElectionPhase phase = e.phase(now);
        if (phase == ElectionPhase.UPCOMING || phase == ElectionPhase.DRAFT) {
            throw ApiException.conflict("NOT_STARTED", "Голосування ще не розпочалося");
        }
        if (phase == ElectionPhase.FINISHED) {
            throw ApiException.conflict("FINISHED", "Голосування вже завершено");
        }
        Student student = students.findById(user.id()).orElseThrow();
        if (!student.isActive()) {
            throw ApiException.forbidden("NOT_ACTIVE_STUDENT", "Статус здобувача освіти неактивний");
        }
        if (!registry.existsByElectionIdAndStudentId(electionId, user.id())) {
            throw ApiException.forbidden("NOT_IN_REGISTRY", "Вас немає в реєстрі виборців цього голосування");
        }
        Candidate candidate = candidates.findById(candidateId == null ? -1 : candidateId)
                .filter(c -> c.getElectionId().equals(electionId))
                .orElseThrow(() -> ApiException.badRequest("BAD_CANDIDATE", "Обраного кандидата немає в бюлетені"));
        if (participations.existsByElectionIdAndStudentId(electionId, user.id())) {
            throw ApiException.conflict("ALREADY_VOTED", "Ви вже проголосували в цьому голосуванні. Повторний голос не приймається");
        }
        try {
            participations.saveAndFlush(new Participation(electionId, user.id(), now));
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("ALREADY_VOTED", "Ви вже проголосували в цьому голосуванні. Повторний голос не приймається");
        }
        String receipt = Hashing.randomReceipt();
        ballots.save(new Ballot(electionId, candidate.getId(), Hashing.sha256(receipt)));
        return new VoteReceipt(receipt,
                "Ваш голос враховано. Збережіть код квитанції: за ним можна перевірити, що бюлетень є в урні. "
                        + "Код не розкриває вашого вибору.");
    }

    /** Перевірка за квитанцією: чи є бюлетень у підрахунку (без розкриття кандидата). */
    @Transactional(readOnly = true)
    public ReceiptCheck checkReceipt(String receipt) {
        if (receipt == null || receipt.isBlank()) {
            throw ApiException.badRequest("EMPTY_RECEIPT", "Введіть код квитанції");
        }
        Optional<Ballot> b = ballots.findByReceiptHash(Hashing.sha256(receipt.trim().toUpperCase()));
        return b.map(x -> new ReceiptCheck(true, elections.findById(x.getElectionId()).map(Election::getTitle).orElse("")))
                .orElse(new ReceiptCheck(false, null));
    }
}
