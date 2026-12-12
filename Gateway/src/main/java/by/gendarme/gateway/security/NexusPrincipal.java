package by.gendarme.gateway.security;

import by.gendarme.shared.security.Roles;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.security.Principal;
import java.util.Set;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NexusPrincipal(
        UUID userId,
        String email,
        String displayName,
        Set<String> roles
) implements Principal {

    public NexusPrincipal {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    @Override
    public String getName() {
        return userId.toString();
    }

    public boolean isAdmin() {
        return roles.contains(Roles.ADMIN);
    }
}
