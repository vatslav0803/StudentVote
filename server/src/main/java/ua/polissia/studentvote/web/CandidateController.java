package ua.polissia.studentvote.web;

import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.polissia.studentvote.security.CurrentUser;
import ua.polissia.studentvote.service.ElectionService;

import java.util.List;

/** Кандидат: перегляд і редагування власної програми до початку голосування. */
@RestController
@RequestMapping("/api/candidate")
public class CandidateController {
    private final ElectionService elections;

    public CandidateController(ElectionService elections) {
        this.elections = elections;
    }

    public record ProgramRequest(@Size(max = 3000) String program) {
    }

    @GetMapping("/me")
    public List<ElectionService.CandidateView> mine(@AuthenticationPrincipal CurrentUser user) {
        return elections.myCandidacies(user);
    }

    @PutMapping("/{candidateId}/program")
    public ElectionService.CandidateView update(@AuthenticationPrincipal CurrentUser user, @PathVariable Long candidateId,
                                                @jakarta.validation.Valid @RequestBody ProgramRequest r) {
        return elections.updateOwnProgram(user, candidateId, r.program());
    }
}
