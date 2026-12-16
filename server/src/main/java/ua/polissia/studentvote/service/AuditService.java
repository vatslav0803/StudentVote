package ua.polissia.studentvote.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.domain.AuditEntry;
import ua.polissia.studentvote.repo.AuditEntryRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Журнал адміністративних дій. Записи утворюють ланцюжок хешів: зміна або видалення
 * будь-якого запису виявляється перевіркою verifyChain(). Вибір виборців у журнал не потрапляє.
 */
@Service
public class AuditService {
    public static final String GENESIS = "0".repeat(64);

    private final AuditEntryRepository repository;
    private final Clock clock;

    public AuditService(AuditEntryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Запис фіксується в окремій транзакції, щоб журнал вівся і з операцій лише для читання. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public synchronized void log(String actor, String action, String details) {
        String prev = repository.findTopByOrderByIdDesc().map(AuditEntry::getHash).orElse(GENESIS);
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MILLIS);
        String hash = Hashing.sha256(payload(prev, now, actor, action, details));
        repository.save(new AuditEntry(now, actor, action, details, prev, hash));
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> all() {
        return repository.findAllByOrderByIdAsc();
    }

    /** @return номер першого пошкодженого запису або -1, якщо ланцюжок цілий */
    @Transactional(readOnly = true)
    public long verifyChain() {
        String prev = GENESIS;
        for (AuditEntry e : repository.findAllByOrderByIdAsc()) {
            String expected = Hashing.sha256(payload(prev, e.getCreatedAt().truncatedTo(ChronoUnit.MILLIS),
                    e.getActor(), e.getAction(), e.getDetails()));
            if (!e.getPrevHash().equals(prev) || !e.getHash().equals(expected)) {
                return e.getId();
            }
            prev = e.getHash();
        }
        return -1;
    }

    private static String payload(String prev, Instant at, String actor, String action, String details) {
        return prev + "|" + at.toEpochMilli() + "|" + actor + "|" + action + "|" + (details == null ? "" : details);
    }
}
