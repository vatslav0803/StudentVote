package ua.polissia.studentvote.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.polissia.studentvote.domain.IdentityLink;
import ua.polissia.studentvote.domain.Participation;
import ua.polissia.studentvote.domain.Student;
import ua.polissia.studentvote.repo.ElectionRepository;
import ua.polissia.studentvote.repo.IdentityLinkRepository;
import ua.polissia.studentvote.repo.ParticipationRepository;
import ua.polissia.studentvote.repo.StudentRepository;
import ua.polissia.studentvote.repo.VoterRegistryRepository;
import ua.polissia.studentvote.security.CurrentUser;
import ua.polissia.studentvote.service.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/** API для студента: голосування, бюлетень, результати, особистий кабінет. */
@RestController
@RequestMapping("/api")
public class StudentController {
    private final ElectionService elections;
    private final VotingService voting;
    private final ResultService results;
    private final StudentRepository students;
    private final IdentityLinkRepository links;
    private final ParticipationRepository participations;
    private final VoterRegistryRepository registry;
    private final ElectionRepository electionRepo;

    public StudentController(ElectionService elections, VotingService voting, ResultService results,
                             StudentRepository students, IdentityLinkRepository links,
                             ParticipationRepository participations, VoterRegistryRepository registry,
                             ElectionRepository electionRepo) {
        this.elections = elections;
        this.voting = voting;
        this.results = results;
        this.students = students;
        this.links = links;
        this.participations = participations;
        this.registry = registry;
        this.electionRepo = electionRepo;
    }

    public record VoteRequest(@NotNull Long candidateId) {
    }

    public record ReceiptRequest(@NotBlank String receipt) {
    }

    public record ParticipationView(Long electionId, String electionTitle, Instant votedAt) {
    }

    public record Profile(Long id, String fullName, String email, String faculty, String groupName, boolean activeStudent,
                          java.util.Set<ua.polissia.studentvote.domain.Role> roles, List<String> linkedProviders,
                          long eligibleElections, List<ParticipationView> history) {
    }

    @GetMapping("/elections")
    public List<ElectionService.ElectionSummary> list(@AuthenticationPrincipal CurrentUser user) {
        return elections.listFor(user);
    }

    @GetMapping("/elections/{id}")
    public ElectionService.ElectionDetails details(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return elections.details(user, id);
    }

    @PostMapping("/elections/{id}/vote")
    public VotingService.VoteReceipt vote(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                                          @Valid @RequestBody VoteRequest req) {
        return voting.vote(user, id, req.candidateId());
    }

    @GetMapping("/elections/{id}/results")
    public ResultService.Results results(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return results.results(user, id);
    }

    @GetMapping("/elections/{id}/protocol.csv")
    public ResponseEntity<byte[]> csv(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=protocol-" + id + ".csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(results.csv(user, id).getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/elections/{id}/protocol.pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=protocol-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(results.pdf(user, id));
    }

    @PostMapping("/ballots/verify")
    public VotingService.ReceiptCheck verifyReceipt(@Valid @RequestBody ReceiptRequest req) {
        return voting.checkReceipt(req.receipt());
    }

    /** Особистий кабінет: статус виборця та історія участі БЕЗ змісту голосів. */
    @GetMapping("/me")
    public Profile me(@AuthenticationPrincipal CurrentUser user) {
        Student s = students.findById(user.id()).orElseThrow();
        List<String> providers = links.findByStudentId(s.getId()).stream()
                .map(IdentityLink::getProvider).map(Enum::name).distinct().toList();
        List<ParticipationView> history = participations.findByStudentIdOrderByVotedAtDesc(s.getId()).stream()
                .map((Participation p) -> new ParticipationView(p.getElectionId(),
                        electionRepo.findById(p.getElectionId()).map(e -> e.getTitle()).orElse(""), p.getVotedAt()))
                .toList();
        return new Profile(s.getId(), s.getFullName(), s.getEmail(), s.getFaculty(), s.getGroupName(), s.isActive(),
                s.getRoles(), providers, registry.findByStudentId(s.getId()).size(), history);
    }
}
