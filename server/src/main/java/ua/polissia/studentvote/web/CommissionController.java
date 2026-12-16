package ua.polissia.studentvote.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.polissia.studentvote.domain.AuditEntry;
import ua.polissia.studentvote.security.CurrentUser;
import ua.polissia.studentvote.service.AuditService;
import ua.polissia.studentvote.service.ResultService;

import java.util.List;

/** Виборча комісія: аудит подій і протоколи. Доступу до зв'язку «виборець — бюлетень» немає (його не існує в БД). */
@RestController
@RequestMapping("/api/commission")
public class CommissionController {
    private final AuditService audit;
    private final ResultService results;

    public CommissionController(AuditService audit, ResultService results) {
        this.audit = audit;
        this.results = results;
    }

    public record ChainCheck(boolean intact, Long brokenEntryId, int entries) {
    }

    @GetMapping("/audit")
    public List<AuditEntry> auditLog() {
        return audit.all();
    }

    @GetMapping("/audit/verify")
    public ChainCheck verify() {
        long broken = audit.verifyChain();
        return new ChainCheck(broken < 0, broken < 0 ? null : broken, audit.all().size());
    }

    @GetMapping("/elections/{id}/protocol")
    public ResultService.Results protocol(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return results.results(user, id);
    }
}
