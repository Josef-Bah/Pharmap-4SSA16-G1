package tn.esprit.pharmap.notification.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import tn.esprit.pharmap.notification.config.RabbitConfig;
import tn.esprit.pharmap.notification.service.EventService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Reads the raw RabbitMQ message, whatever the service and the class it comes from. */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventListener {

    private static final String BEARER = "Bearer ";

    private final ObjectMapper json;
    private final JwtDecoder jwtDecoder;
    private final EventService events;

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onEvent(Message message) {
        String type = message.getMessageProperties().getReceivedRoutingKey();
        Map<String, Object> payload = json.readValue(message.getBody(), new TypeReference<>() { });
        String token = token(message);
        Jwt user = verified(token);
        String author = user != null ? user.getClaimAsString("preferred_username")
                : token == null ? "system (no token)" : "unverified";
        events.handle(new IncomingEvent(id(type, payload, message.getBody()), type, payload, author,
                user != null ? BEARER + token : null));
    }

    /** RabbitMQ may deliver a message twice: the same content must give the same id. */
    private static String id(String type, Map<String, Object> payload, byte[] body) {
        return payload.get("eventId") instanceof String eventId ? eventId
                : type + ":" + DigestUtils.md5DigestAsHex(body);
    }

    private static String token(Message message) {
        // Read as an Object: RabbitMQ delivers values over 1024 bytes, such as a token, as a LongString
        Object header = message.getMessageProperties().getHeaders().get(HttpHeaders.AUTHORIZATION);
        String value = header instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8)
                : header == null ? "" : header.toString();
        return value.startsWith(BEARER) ? value.substring(BEARER.length()) : null;
    }

    /** Same checks as for an HTTP request (signature, expiry, issuer): a header alone proves nothing. */
    private Jwt verified(String token) {
        if (token == null) {
            return null;
        }
        try {
            return jwtDecoder.decode(token);
        } catch (JwtException ex) {
            log.warn("Event with an invalid token: {}", ex.getMessage());
            return null;
        }
    }
}
