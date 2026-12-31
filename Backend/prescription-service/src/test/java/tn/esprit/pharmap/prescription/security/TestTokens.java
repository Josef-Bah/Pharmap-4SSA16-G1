package tn.esprit.pharmap.prescription.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Jetons semblables à ceux de Keycloak (claims sub, realm_access.roles et pharmacyId). */
public final class TestTokens {

    private TestTokens() {
    }

    public static Jwt jwt(String subject, String role, Long pharmacyId) {
        Jwt.Builder builder = Jwt.withTokenValue("jeton-" + subject).header("alg", "RS256")
                .subject(subject).claim("preferred_username", subject)
                .claim("realm_access", Map.of("roles", List.of(role, "offline_access")))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300));
        return pharmacyId == null ? builder.build() : builder.claim("pharmacyId", pharmacyId).build();
    }

    public static JwtAuthenticationToken authentication(Jwt jwt) {
        return new JwtAuthenticationToken(jwt, new KeycloakRolesConverter().convert(jwt));
    }

    public static JwtAuthenticationToken patient(String subject) {
        return authentication(jwt(subject, "PATIENT", null));
    }

    public static JwtAuthenticationToken pharmacist(long pharmacyId) {
        return authentication(jwt("pharmacien-" + pharmacyId, "PHARMACIST", pharmacyId));
    }

    public static JwtAuthenticationToken admin() {
        return authentication(jwt("admin", "ADMIN", null));
    }
}
