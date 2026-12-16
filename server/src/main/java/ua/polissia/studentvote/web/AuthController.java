package ua.polissia.studentvote.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;
import ua.polissia.studentvote.domain.IdentityProviderType;
import ua.polissia.studentvote.domain.Role;
import ua.polissia.studentvote.security.TokenAuthenticationFilter;
import ua.polissia.studentvote.service.AuthService;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public record EmailRequest(@NotBlank @Size(max = 254) String email) {
    }

    public record VerifyRequest(@NotBlank String challengeId, @NotBlank @Size(min = 6, max = 6) String code) {
    }

    public record DemoRequest(@NotBlank String subject) {
    }

    public record LoginResponse(String token, Long studentId, String fullName, String email, Set<Role> roles,
                                IdentityProviderType provider, boolean demoIdentity) {
        static LoginResponse of(AuthService.LoginResult r) {
            return new LoginResponse(r.token(), r.student().getId(), r.student().getFullName(), r.student().getEmail(),
                    r.student().getRoles(), r.provider(), r.provider() != IdentityProviderType.EMAIL);
        }
    }

    @PostMapping("/email/request")
    public AuthService.EmailChallenge requestCode(@Valid @RequestBody EmailRequest req) {
        return auth.requestEmailCode(req.email());
    }

    @PostMapping("/email/verify")
    public LoginResponse verify(@Valid @RequestBody VerifyRequest req) {
        return LoginResponse.of(auth.verifyEmailCode(req.challengeId(), req.code()));
    }

    /** Імітатор Дії / BankID: перелік тестових осіб. */
    @GetMapping("/demo/{provider}/identities")
    public List<AuthService.DemoIdentity> demoIdentities(@PathVariable IdentityProviderType provider) {
        return auth.demoIdentities(provider);
    }

    /** Імітатор Дії / BankID: вхід тестової особи. Позначається demoIdentity=true. */
    @PostMapping("/demo/{provider}")
    public LoginResponse demoLogin(@PathVariable IdentityProviderType provider, @Valid @RequestBody DemoRequest req) {
        return LoginResponse.of(auth.demoLogin(provider, req.subject()));
    }

    @PostMapping("/logout")
    public void logout(HttpServletRequest request) {
        auth.logout(TokenAuthenticationFilter.bearer(request));
    }
}
