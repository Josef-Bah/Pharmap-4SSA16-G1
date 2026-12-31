package tn.esprit.pharmap.prescription.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** Donne la valeur de l'en-tête Authorization à recopier dans un appel sortant (Feign ou RabbitMQ). */
public final class TokenRelay {

    private TokenRelay() {
    }

    /** {@code Bearer <jeton>} de l'utilisateur en cours ; vide pour une tâche planifiée (aucun utilisateur). */
    public static Optional<String> currentAuthorization() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken caller
                ? Optional.of("Bearer " + caller.getToken().getTokenValue())
                : Optional.empty();
    }
}
