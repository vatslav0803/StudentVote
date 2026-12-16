package ua.polissia.studentvote.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import ua.polissia.studentvote.service.AuthService;

import java.io.IOException;
import java.util.EnumSet;
import java.util.List;

/** Перевіряє заголовок Authorization: Bearer &lt;token&gt; і встановлює користувача запиту. */
public class TokenAuthenticationFilter extends OncePerRequestFilter {
    private final AuthService authService;

    public TokenAuthenticationFilter(AuthService authService) {
        this.authService = authService;
    }

    public static String bearer(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        return header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        authService.resolve(bearer(request)).ifPresent(session -> {
            var s = session.student();
            CurrentUser user = new CurrentUser(s.getId(), s.getEmail(), s.getFullName(),
                    EnumSet.copyOf(s.getRoles()), session.provider());
            List<SimpleGrantedAuthority> authorities = s.getRoles().stream()
                    .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name())).toList();
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user, null, authorities));
        });
        chain.doFilter(request, response);
    }
}
