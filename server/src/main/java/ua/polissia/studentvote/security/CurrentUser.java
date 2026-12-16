package ua.polissia.studentvote.security;

import ua.polissia.studentvote.domain.IdentityProviderType;
import ua.polissia.studentvote.domain.Role;

import java.util.Set;

/** Автентифікований користувач поточного запиту. */
public record CurrentUser(Long id, String email, String fullName, Set<Role> roles, IdentityProviderType provider) {
    public boolean has(Role role) {
        return roles.contains(role);
    }
}
