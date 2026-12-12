package by.gendarme.gateway.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JwtRoleConverter {

    private JwtRoleConverter() {
    }

    public static Set<String> roles(Jwt jwt) {
        Set<String> roles = new LinkedHashSet<>();

        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map) {
            collect(map.get("roles"), roles);
        }

        Object resourceAccess = jwt.getClaim("resource_access");
        if (resourceAccess instanceof Map<?, ?> clients) {
            for (Object client : clients.values()) {
                if (client instanceof Map<?, ?> clientMap) {
                    collect(clientMap.get("roles"), roles);
                }
            }
        }

        String scope = jwt.getClaimAsString("scope");
        if (scope != null) {
            for (String item : scope.split(" ")) {
                if (!item.isBlank()) {
                    roles.add(item);
                }
            }
        }

        if (roles.isEmpty()) {
            roles.add("USER");
        }
        return roles;
    }

    public static Collection<GrantedAuthority> authorities(Set<String> roles) {
        return roles.stream()
                .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                .map(String::toUpperCase)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    private static void collect(Object value, Set<String> target) {
        if (value instanceof Collection<?> collection) {
            for (Object role : collection) {
                if (role != null) {
                    target.add(String.valueOf(role));
                }
            }
        }
    }
}
