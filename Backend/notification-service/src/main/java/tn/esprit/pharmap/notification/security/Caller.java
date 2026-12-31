package tn.esprit.pharmap.notification.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.pharmap.notification.model.Recipient;

import java.util.List;

/** Identity read from the token, never from a request parameter. */
public final class Caller {

    private Caller() {
    }

    /** The user, plus the pharmacy of the {@code pharmacyId} claim for a PHARMACIST. */
    public static List<String> recipients(JwtAuthenticationToken caller) {
        Jwt token = caller.getToken();
        String user = Recipient.user(token.getSubject());
        boolean pharmacist = caller.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_PHARMACIST".equals(authority.getAuthority()));
        return pharmacist && token.getClaims().get("pharmacyId") instanceof Number id
                ? List.of(user, Recipient.pharmacy(id.longValue()))
                : List.of(user);
    }
}
