package by.gendarme.userservice.security;

import by.gendarme.shared.security.Roles;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserContext(
        UUID userId,
        String email,
        String displayName,
        Set<String> roles
) {
    public UserContext {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    public boolean isAdmin() {
        return roles.contains(Roles.ADMIN) || roles.contains("ROLE_ADMIN");
    }

    public static Set<String> parseRoles(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of(Roles.USER);
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.startsWith("ROLE_") ? s.substring(5) : s)
                .map(String::toUpperCase)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
