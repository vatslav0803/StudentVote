package ua.polissia.studentvote.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.polissia.studentvote.domain.*;
import ua.polissia.studentvote.repo.*;
import ua.polissia.studentvote.security.CurrentUser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Автоматичний підрахунок голосів, підсумковий протокол і експорт у CSV/PDF. */
@Service
public class ResultService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Kyiv"));

    private final ElectionService electionService;
    private final CandidateRepository candidates;
    private final BallotRepository ballots;
    private final ParticipationRepository participations;
    private final VoterRegistryRepository registry;
    private final AuditService audit;
    private final Clock clock;

    public ResultService(ElectionService electionService, CandidateRepository candidates, BallotRepository ballots,
                         ParticipationRepository participations, VoterRegistryRepository registry,
                         AuditService audit, Clock clock) {
        this.electionService = electionService;
        this.candidates = candidates;
        this.ballots = ballots;
        this.participations = participations;
        this.registry = registry;
        this.audit = audit;
        this.clock = clock;
    }

    public record CandidateResult(Long candidateId, String fullName, long votes, double percent, boolean winner) {
    }

    public record Results(Long electionId, String title, Instant startsAt, Instant endsAt, long registered,
                          long participated, long ballotsCount, double turnoutPercent,
                          List<CandidateResult> candidates, boolean integrityOk, String checksum,
                          Instant generatedAt) {
    }

    @Transactional(readOnly = true)
    public Results results(CurrentUser user, Long electionId) {
        Election e = electionService.visible(user, electionId);
        boolean staff = user.has(Role.ADMIN) || user.has(Role.COMMISSION);
        ElectionPhase phase = e.phase(Instant.now(clock));
        if (phase != ElectionPhase.FINISHED) {
            throw ApiException.conflict("NOT_FINISHED", "Результати будуть доступні після завершення голосування");
        }
        if (!e.isResultsPublished() && !staff) {
            throw ApiException.conflict("NOT_PUBLISHED", "Результати ще не оприлюднено");
        }
        return count(e);
    }

    /** Підрахунок: сумуються бюлетені за кандидатами; перевіряється відповідність кількості бюлетенів і учасників. */
    Results count(Election e) {
        Map<Long, Long> votes = new HashMap<>();
        for (Object[] row : ballots.countVotesByCandidate(e.getId())) {
            votes.put((Long) row[0], (Long) row[1]);
        }
        long total = ballots.countByElectionId(e.getId());
        long participated = participations.countByElectionId(e.getId());
        long registered = registry.countByElectionId(e.getId());
        long max = votes.values().stream().mapToLong(Long::longValue).max().orElse(0);

        List<CandidateResult> list = new ArrayList<>();
        for (Candidate c : candidates.findByElectionIdOrderBySortOrderAscIdAsc(e.getId())) {
            long v = votes.getOrDefault(c.getId(), 0L);
            list.add(new CandidateResult(c.getId(), c.getFullName(), v, percent(v, total), max > 0 && v == max));
        }
        list.sort(Comparator.comparingLong(CandidateResult::votes).reversed());

        StringBuilder sb = new StringBuilder();
        for (Ballot b : ballots.findForChecksum(e.getId())) {
            sb.append(b.getCandidateId()).append(':').append(b.getReceiptHash()).append('\n');
        }
        return new Results(e.getId(), e.getTitle(), e.getStartsAt(), e.getEndsAt(), registered, participated, total,
                percent(participated, registered), list, total == participated, Hashing.sha256(sb.toString()),
                Instant.now(clock));
    }

    private static double percent(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 10000.0 / whole) / 100.0;
    }

    // ------------------------------------------------------------------ експорт
    @Transactional
    public String csv(CurrentUser user, Long electionId) {
        Results r = results(user, electionId);
        StringBuilder sb = new StringBuilder("﻿"); // BOM, щоб Excel коректно відкрив кирилицю
        sb.append("Голосування;").append(csvCell(r.title())).append('\n');
        sb.append("Період;").append(FMT.format(r.startsAt())).append(" – ").append(FMT.format(r.endsAt())).append('\n');
        sb.append("У реєстрі виборців;").append(r.registered()).append('\n');
        sb.append("Взяли участь;").append(r.participated()).append('\n');
        sb.append("Явка, %;").append(r.turnoutPercent()).append('\n');
        sb.append('\n').append("Кандидат;Голосів;Відсоток;Переможець\n");
        for (CandidateResult c : r.candidates()) {
            sb.append(csvCell(c.fullName())).append(';').append(c.votes()).append(';').append(c.percent()).append(';')
                    .append(c.winner() ? "так" : "").append('\n');
        }
        sb.append('\n').append("Контрольна сума бюлетенів (SHA-256);").append(r.checksum()).append('\n');
        sb.append("Цілісність (бюлетенів = учасників);").append(r.integrityOk() ? "так" : "НІ").append('\n');
        audit.log(user.email(), "PROTOCOL_EXPORT", "election=" + electionId + "; format=CSV");
        return sb.toString();
    }

    private static String csvCell(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    @Transactional
    public byte[] pdf(CurrentUser user, Long electionId) {
        Results r = results(user, electionId);
        try (InputStream fontStream = getClass().getResourceAsStream("/fonts/DejaVuSans.ttf");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] fontBytes = Objects.requireNonNull(fontStream).readAllBytes();
            BaseFont bf = BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, fontBytes, null);
            Font title = new Font(bf, 15, Font.BOLD);
            Font normal = new Font(bf, 11);
            Font small = new Font(bf, 8);

            Document doc = new Document(PageSize.A4, 50, 40, 50, 40);
            PdfWriter.getInstance(doc, out);
            doc.open();
            Paragraph h = new Paragraph("ПІДСУМКОВИЙ ПРОТОКОЛ", title);
            h.setAlignment(Element.ALIGN_CENTER);
            doc.add(h);
            Paragraph t = new Paragraph(r.title(), normal);
            t.setAlignment(Element.ALIGN_CENTER);
            t.setSpacingAfter(12);
            doc.add(t);
            doc.add(new Paragraph("Період голосування: " + FMT.format(r.startsAt()) + " – " + FMT.format(r.endsAt()), normal));
            doc.add(new Paragraph("Кількість виборців у реєстрі: " + r.registered(), normal));
            doc.add(new Paragraph("Кількість виборців, які взяли участь: " + r.participated(), normal));
            doc.add(new Paragraph("Кількість бюлетенів в урні: " + r.ballotsCount(), normal));
            Paragraph turnout = new Paragraph("Явка: " + r.turnoutPercent() + " %", normal);
            turnout.setSpacingAfter(10);
            doc.add(turnout);

            PdfPTable table = new PdfPTable(new float[]{6, 2, 2, 2});
            table.setWidthPercentage(100);
            for (String head : List.of("Кандидат / варіант", "Голосів", "%", "Результат")) {
                PdfPCell cell = new PdfPCell(new Phrase(head, new Font(bf, 11, Font.BOLD)));
                cell.setPadding(5);
                table.addCell(cell);
            }
            for (CandidateResult c : r.candidates()) {
                table.addCell(cell(c.fullName(), normal));
                table.addCell(cell(String.valueOf(c.votes()), normal));
                table.addCell(cell(String.valueOf(c.percent()), normal));
                table.addCell(cell(c.winner() ? "найбільше голосів" : "", normal));
            }
            doc.add(table);

            Paragraph integrity = new Paragraph("Перевірка цілісності (кількість бюлетенів дорівнює кількості учасників): "
                    + (r.integrityOk() ? "пройдено" : "НЕ ПРОЙДЕНО"), normal);
            integrity.setSpacingBefore(12);
            doc.add(integrity);
            doc.add(new Paragraph("Контрольна сума бюлетенів SHA-256: " + r.checksum(), small));
            doc.add(new Paragraph("Сформовано: " + FMT.format(r.generatedAt()) + ". Прототип StudentVote — навчальний проєкт, "
                    + "не призначений для офіційних виборів без аудиту.", small));
            doc.close();
            audit.log(user.email(), "PROTOCOL_EXPORT", "election=" + electionId + "; format=PDF");
            return out.toByteArray();
        } catch (IOException | DocumentException ex) {
            throw new IllegalStateException("Не вдалося сформувати PDF", ex);
        }
    }

    private static PdfPCell cell(String text, Font font) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setPadding(5);
        return c;
    }
}
