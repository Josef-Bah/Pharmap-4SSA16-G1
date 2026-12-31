package tn.esprit.pharmap.prescription.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.security.KeycloakRolesConverter;

/**
 * Traite un message RabbitMQ au nom de l'utilisateur dont le jeton est dans l'en-tête {@code Authorization} :
 * un événement publié pendant le traitement (prescription.used) repart alors avec ce même jeton.
 * <ul>
 *     <li>Jeton valide : le message est traité avec cet utilisateur.</li>
 *     <li>Jeton falsifié ou d'un autre émetteur : le message est ignoré.</li>
 *     <li>Pas de jeton : accepté, avec un avertissement (reservation-service ne le propage pas encore).</li>
 * </ul>
 * L'expiration n'est pas contrôlée : un jeton dure 5 minutes, un message peut attendre plus longtemps dans la file.
 * La signature et l'émetteur suffisent à prouver l'origine du message.
 */
@Component
public class MessageCaller {

    private static final Logger log = LoggerFactory.getLogger(MessageCaller.class);
    private static final String BEARER = "Bearer ";

    private final JwtDecoder decoder;

    @Autowired
    public MessageCaller(@Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
                         @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        this(signatureAndIssuerOnly(jwkSetUri, issuer));
    }

    MessageCaller(JwtDecoder decoder) {
        this.decoder = decoder;
    }

    private static JwtDecoder signatureAndIssuerOnly(String jwkSetUri, String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(new JwtIssuerValidator(issuer));
        return decoder;
    }

    /** @return false si le message a été refusé (jeton invalide). */
    public boolean runAs(String routingKey, String authorization, Runnable work) {
        if (authorization == null || !authorization.startsWith(BEARER)) {
            log.warn("Événement {} reçu sans jeton", routingKey);
            work.run();
            return true;
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(authorization.substring(BEARER.length()));
        } catch (JwtException e) {
            log.warn("Événement {} refusé : jeton invalide ({})", routingKey, e.getMessage());
            return false;
        }
        log.info("Événement {} reçu avec le jeton de {}", routingKey, jwt.getClaimAsString("preferred_username"));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new JwtAuthenticationToken(jwt, new KeycloakRolesConverter().convert(jwt)));
        SecurityContextHolder.setContext(context);
        try {
            work.run();
            return true;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
