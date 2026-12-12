package by.gendarme.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JwtRoleConverterTest {

    @Test
    void extractsRealmAndScopeRoles() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", "demo")
                .claim("realm_access", Map.of("roles", List.of("user", "admin")))
                .claim("scope", "openid profile")
                .build();

        Set<String> roles = JwtRoleConverter.roles(jwt);

        assertThat(roles).contains("user", "admin", "openid", "profile");
        assertThat(JwtRoleConverter.authorities(roles))
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void fallsBackToUserRole() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", "demo")
                .build();

        assertThat(JwtRoleConverter.roles(jwt)).containsExactly("USER");
    }
}
