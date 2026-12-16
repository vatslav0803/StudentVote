package ua.polissia.studentvote.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.domain.*;
import ua.polissia.studentvote.repo.*;
import ua.polissia.studentvote.service.Hashing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Демонстраційні дані (лише при app.demo-mode=true і порожній БД):
 * студенти, адміністратор, член комісії, тестові особи для імітаторів Дії/BankID,
 * три голосування — активне, майбутнє і завершене з оприлюдненими результатами.
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AppProperties props;
    private final StudentRepository students;
    private final IdentityLinkRepository links;
    private final ElectionRepository elections;
    private final CandidateRepository candidates;
    private final VoterRegistryRepository registry;
    private final ParticipationRepository participations;
    private final BallotRepository ballots;
    private final Clock clock;

    public DemoDataSeeder(AppProperties props, StudentRepository students, IdentityLinkRepository links,
                          ElectionRepository elections, CandidateRepository candidates, VoterRegistryRepository registry,
                          ParticipationRepository participations, BallotRepository ballots, Clock clock) {
        this.props = props;
        this.students = students;
        this.links = links;
        this.elections = elections;
        this.candidates = candidates;
        this.registry = registry;
        this.participations = participations;
        this.ballots = ballots;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!props.demoMode() || students.count() > 0) return;
        String d = "@" + props.allowedEmailDomain();

        Student admin = student("admin" + d, "Адміністратор системи", null, null, Role.ADMIN);
        Student commission = student("komisiya" + d, "Член виборчої комісії Ірина Коваль", null, null, Role.COMMISSION);
        Student s1 = student("student1" + d, "Олена Мельник", "Факультет інформаційних технологій", "КН-23");
        Student s2 = student("student2" + d, "Андрій Бондар", "Факультет інформаційних технологій", "КН-23");
        Student s3 = student("student3" + d, "Марія Ткачук", "Факультет інформаційних технологій", "ІПЗ-24");
        Student s4 = student("student4" + d, "Дмитро Савчук", "Агрономічний факультет", "АГ-22", Role.CANDIDATE);
        Student s5 = student("student5" + d, "Софія Литвин", "Факультет економіки", "ЕК-23", Role.CANDIDATE);
        Student s6 = student("student6" + d, "Максим Гнатюк", "Факультет інформаційних технологій", "КН-24", Role.CANDIDATE);
        Student expelled = student("student7" + d, "Віктор Петренко (відрахований)", "Факультет економіки", "ЕК-21");
        expelled.setActive(false);

        // Тестові особи імітаторів: один профіль — кілька способів входу.
        links.save(new IdentityLink(s1.getId(), IdentityProviderType.DIIA_DEMO, "DIIA-DEMO-0001"));
        links.save(new IdentityLink(s1.getId(), IdentityProviderType.BANKID_DEMO, "BANKID-DEMO-0001"));
        links.save(new IdentityLink(s2.getId(), IdentityProviderType.DIIA_DEMO, "DIIA-DEMO-0002"));
        links.save(new IdentityLink(s3.getId(), IdentityProviderType.BANKID_DEMO, "BANKID-DEMO-0003"));

        List<Student> voters = List.of(s1, s2, s3, s4, s5, s6, commission);
        Instant now = Instant.now(clock);

        // 1. Активні вибори
        Election active = open(new Election("Вибори голови студентської ради 2026",
                "Таємне голосування за кандидатів на посаду голови студентської ради університету.",
                now.minus(Duration.ofHours(2)), now.plus(Duration.ofDays(7))));
        candidates.save(new Candidate(active.getId(), s4.getFullName(),
                "Оновлення гуртожитків, прозорий бюджет студентської ради, щомісячні звіти.", s4.getId(), 1));
        candidates.save(new Candidate(active.getId(), s5.getFullName(),
                "Стипендіальні консультації, кар'єрний центр, більше спортивних секцій.", s5.getId(), 2));
        candidates.save(new Candidate(active.getId(), s6.getFullName(),
                "Цифровий кампус: електронні сервіси для студентів, Wi-Fi в аудиторіях.", s6.getId(), 3));
        voters.forEach(v -> registry.save(new VoterRegistryEntry(active.getId(), v.getId())));

        // 2. Майбутнє опитування
        Election upcoming = open(new Election("Опитування: формат Дня факультету ІТ",
                "Оберіть формат проведення Дня факультету.",
                now.plus(Duration.ofDays(3)), now.plus(Duration.ofDays(5))));
        candidates.save(new Candidate(upcoming.getId(), "Хакатон", "24-годинний командний хакатон.", null, 1));
        candidates.save(new Candidate(upcoming.getId(), "Конференція", "Доповіді випускників і ІТ-компаній.", null, 2));
        candidates.save(new Candidate(upcoming.getId(), "Спортивне свято", "Турніри між групами.", null, 3));
        voters.forEach(v -> registry.save(new VoterRegistryEntry(upcoming.getId(), v.getId())));

        // 3. Завершені вибори з оприлюдненими результатами
        Election finished = new Election("Вибори старости гуртожитку №2",
                "Голосування мешканців гуртожитку.", now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(3)));
        finished.setStatus(ElectionStatus.OPEN);
        finished.setResultsPublished(true);
        elections.save(finished);
        Candidate a = candidates.save(new Candidate(finished.getId(), "Ярослав Кравчук", "Порядок і чистота.", null, 1));
        Candidate b = candidates.save(new Candidate(finished.getId(), "Наталія Шевчук", "Нові пральні машини.", null, 2));
        List<Student> dorm = List.of(s2, s3, s4, s5, s6);
        List<Candidate> choice = new ArrayList<>(List.of(a, b, b, a, b));
        for (int i = 0; i < dorm.size(); i++) {
            registry.save(new VoterRegistryEntry(finished.getId(), dorm.get(i).getId()));
            participations.save(new Participation(finished.getId(), dorm.get(i).getId(), now.minus(Duration.ofDays(5))));
            ballots.save(new Ballot(finished.getId(), choice.get(i).getId(), Hashing.sha256(Hashing.randomReceipt())));
        }
        registry.save(new VoterRegistryEntry(finished.getId(), s1.getId())); // не голосувала

        log.info("Демонстраційні дані створено. Адміністратор: {}, комісія: {}", admin.getEmail(), commission.getEmail());
    }

    private Election open(Election e) {
        e.setStatus(ElectionStatus.OPEN);
        return elections.save(e);
    }

    private Student student(String email, String name, String faculty, String group, Role... extra) {
        Student s = new Student(email, name, faculty, group);
        for (Role r : extra) s.getRoles().add(r);
        return students.save(s);
    }
}
