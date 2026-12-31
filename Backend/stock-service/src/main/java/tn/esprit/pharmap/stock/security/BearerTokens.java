package tn.esprit.pharmap.stock.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** Accès au jeton de l'utilisateur courant, pour le transmettre aux appels sortants. */
public final class BearerTokens {

    public static final String PREFIX = "Bearer ";

    private BearerTokens() {
    }

    /** Vide hors d'une requête authentifiée : appel public ou tâche planifiée. */
    public static Optional<String> current() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken caller
                ? Optional.of(caller.getToken().getTokenValue())
                : Optional.empty();
    }
}
