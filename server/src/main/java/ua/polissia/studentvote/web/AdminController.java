package ua.polissia.studentvote.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.polissia.studentvote.domain.Candidate;
import ua.polissia.studentvote.domain.Election;
import ua.polissia.studentvote.domain.Role;
import ua.polissia.studentvote.security.CurrentUser;
import ua.polissia.studentvote.service.ElectionService;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Панель адміністратора: голосування, кандидати, реєстр виборців, ролі. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final ElectionService elections;

    public AdminController(ElectionService elections) {
        this.elections = elections;
    }

    public record ElectionRequest(@NotBlank @Size(max = 200) String title, @Size(max = 2000) String description,
                                  @NotNull Instant startsAt, @NotNull Instant endsAt) {
    }

    public record CandidateRequest(@NotBlank @Size(max = 150) String fullName, @Size(max = 3000) String program,
                                   String studentEmail) {
    }

    public record RegistryRequest(List<String> emails, boolean allActiveStudents) {
    }

    public record RolesRequest(@NotBlank String email, @NotNull Set<Role> roles) {
    }

    public record IdResponse(Long id) {
    }

    @PostMapping("/elections")
    public IdResponse create(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody ElectionRequest r) {
        Election e = elections.create(admin, r.title(), r.description(), r.startsAt(), r.endsAt());
        return new IdResponse(e.getId());
    }

    @PutMapping("/elections/{id}")
    public IdResponse update(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                             @Valid @RequestBody ElectionRequest r) {
        return new IdResponse(elections.update(admin, id, r.title(), r.description(), r.startsAt(), r.endsAt()).getId());
    }

    @PostMapping("/elections/{id}/candidates")
    public IdResponse addCandidate(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                   @Valid @RequestBody CandidateRequest r) {
        Candidate c = elections.addCandidate(admin, id, r.fullName(), r.program(), r.studentEmail());
        return new IdResponse(c.getId());
    }

    @DeleteMapping("/elections/{id}/candidates/{candidateId}")
    public void removeCandidate(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                @PathVariable Long candidateId) {
        elections.removeCandidate(admin, id, candidateId);
    }

    @PostMapping("/elections/{id}/registry")
    public ElectionService.RegistryInfo addRegistry(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                                    @RequestBody RegistryRequest r) {
        return elections.addToRegistry(admin, id, r.emails(), r.allActiveStudents());
    }

    @GetMapping("/elections/{id}/registry")
    public ElectionService.RegistryInfo registry(@PathVariable Long id) {
        return elections.registryInfo(id);
    }

    @PostMapping("/elections/{id}/open")
    public IdResponse open(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id) {
        return new IdResponse(elections.open(admin, id).getId());
    }

    @PostMapping("/elections/{id}/close")
    public IdResponse close(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id) {
        return new IdResponse(elections.close(admin, id).getId());
    }

    @PostMapping("/elections/{id}/publish")
    public IdResponse publish(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id) {
        return new IdResponse(elections.publishResults(admin, id).getId());
    }

    @PutMapping("/roles")
    public void roles(@AuthenticationPrincipal CurrentUser admin, @Valid @RequestBody RolesRequest r) {
        elections.setRoles(admin, r.email(), r.roles());
    }
}
