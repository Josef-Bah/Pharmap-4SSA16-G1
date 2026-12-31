package tn.esprit.pharmap.stock.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.List;
import java.util.Map;

/** Jetons de test, de la même forme que ceux de Keycloak. Leur valeur est « jeton-&lt;utilisateur&gt; ». */
public final class TestTokens {

    private TestTokens() {
    }

    public static Jwt jwt(String user, Long pharmacyId, String... roles) {
        Jwt.Builder token = Jwt.withTokenValue("jeton-" + user)
                .header("alg", "RS256")
                .subject(user)
                .claim("preferred_username", user)
                .claim("realm_access", Map.of("roles", List.of(roles)));
        if (pharmacyId != null) {
            token.claim("pharmacyId", pharmacyId);
        }
        return token.build();
    }

    public static JwtAuthenticationConverter converter() {
        return new SecurityConfig().jwtAuthenticationConverter();
    }

    public static Authentication authentication(String user, Long pharmacyId, String... roles) {
        return converter().convert(jwt(user, pharmacyId, roles));
    }
}
