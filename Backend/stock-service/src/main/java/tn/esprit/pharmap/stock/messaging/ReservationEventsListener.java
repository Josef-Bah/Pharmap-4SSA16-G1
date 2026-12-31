package tn.esprit.pharmap.stock.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.security.BearerTokens;
import tn.esprit.pharmap.stock.service.StockService;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Consomme {@code reservation.cancelled} et {@code reservation.expired} publiés par
 * reservation-service et libère le stock bloqué. Le traitement est idempotent : un message
 * rejoué ou une réservation inconnue sont ignorés sans erreur.
 * <p>
 * <b>Sécurité.</b> Le jeton de l'en-tête {@code Authorization} est vérifié comme pour une requête
 * HTTP, puis l'utilisateur est placé dans le contexte de sécurité : l'événement publié ensuite
 * (stock.replenished) porte donc le même jeton. Un jeton invalide ou expiré fait rejeter le message ;
 * si une libération est ainsi perdue, l'expiration automatique du blocage prend le relais.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class ReservationEventsListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventsListener.class);
    private static final String EXPIRED = "reservation.expired";

    private final StockService stock;
    private final JsonMapper json;
    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtConverter;
    private final boolean tokenRequired;

    public ReservationEventsListener(StockService stock, JsonMapper json, JwtDecoder jwtDecoder,
                                     JwtAuthenticationConverter jwtConverter,
                                     @Value("${pharmap.messaging.require-token:false}") boolean tokenRequired) {
        this.stock = stock;
        this.json = json;
        this.jwtDecoder = jwtDecoder;
        this.jwtConverter = jwtConverter;
        this.tokenRequired = tokenRequired;
    }

    @RabbitListener(queues = RabbitConfig.RESERVATION_QUEUE)
    public void onReservationEvent(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        Long reservationId = extractReservationId(new String(message.getBody(), StandardCharsets.UTF_8));
        if (reservationId == null) {
            log.warn("Événement {} ignoré : reservationId absent ou illisible", routingKey);
            return;
        }
        Authentication user = authenticate(message, routingKey);
        HoldStatus closing = EXPIRED.equals(routingKey) ? HoldStatus.EXPIRED : HoldStatus.RELEASED;
        try {
            if (user != null) {
                SecurityContextHolder.setContext(new SecurityContextImpl(user));
            }
            log.info("Événement {} pour la réservation {}, au nom de {}", routingKey, reservationId,
                    user == null ? "système (sans jeton)" : user.getName());
            stock.releaseFromEvent(reservationId, closing);
        } finally {
            SecurityContextHolder.clearContext();   // le thread du listener est réutilisé
        }
    }

    /** @return l'utilisateur du jeton, ou null si le message n'en porte pas et que c'est permis */
    private Authentication authenticate(Message message, String routingKey) {
        // Lu comme un Object : au-delà de 1024 octets, RabbitMQ livre un LongString et non un String
        Object header = message.getMessageProperties().getHeaders().get(HttpHeaders.AUTHORIZATION);
        if (header == null) {
            // L'expiration est décidée par une tâche planifiée : il n'y a pas d'utilisateur, donc pas de jeton
            if (tokenRequired && !EXPIRED.equals(routingKey)) {
                throw rejected(routingKey, "jeton absent", null);
            }
            return null;
        }
        String value = header.toString();
        if (!value.startsWith(BearerTokens.PREFIX)) {
            throw rejected(routingKey, "en-tête Authorization illisible", null);
        }
        try {
            return jwtConverter.convert(jwtDecoder.decode(value.substring(BearerTokens.PREFIX.length())));
        } catch (JwtException invalid) {
            throw rejected(routingKey, invalid.getMessage(), invalid);
        }
    }

    private static AmqpRejectAndDontRequeueException rejected(String routingKey, String reason, Exception cause) {
        log.warn("Événement {} refusé : {}", routingKey, reason);
        return new AmqpRejectAndDontRequeueException("Événement refusé : " + reason, cause);
    }

    private Long extractReservationId(String body) {
        try {
            Map<?, ?> map = json.readValue(body, Map.class);
            Object id = map.get("reservationId");
            return id instanceof Number number ? number.longValue() : null;
        } catch (RuntimeException unreadable) {
            return null;
        }
    }
}
