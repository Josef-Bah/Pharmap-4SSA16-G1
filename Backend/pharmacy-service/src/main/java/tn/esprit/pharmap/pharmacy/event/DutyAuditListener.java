package tn.esprit.pharmap.pharmacy.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.Objects;

import tn.esprit.pharmap.pharmacy.config.RabbitConfig;

/**
 * Keeps a trace of who changed the duty schedule. The author is read from the token carried by the message,
 * after the same checks as for an HTTP request (signature, expiry, issuer): a header alone proves nothing.
 * All instances share one queue, so each event is handled once.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DutyAuditListener {

    private static final String BEARER = "Bearer ";

    private final JwtDecoder jwtDecoder;

    @RabbitListener(queues = RabbitConfig.DUTY_AUDIT_QUEUE)
    public void onDutyChanged(DutyChangedEvent event, Message message) {
        // Read as an Object: RabbitMQ delivers values over 1024 bytes, such as a token, as a LongString
        Object authorization = message.getMessageProperties().getHeaders().get(HttpHeaders.AUTHORIZATION);
        log.info("AUDIT duty {} for pharmacy {} ({} to {}) by {}", event.action(), event.pharmacyId(),
                event.startDate(), event.endDate(), author(Objects.toString(authorization, null)));
    }

    private String author(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER)) {
            return "unknown (no token)";
        }
        try {
            Jwt token = jwtDecoder.decode(authorization.substring(BEARER.length()));
            return token.getClaimAsString("preferred_username");
        } catch (JwtException ex) {
            return "unverified (" + ex.getMessage() + ")";
        }
    }
}
