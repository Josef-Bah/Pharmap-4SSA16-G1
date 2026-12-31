package tn.esprit.pharmap.prescription.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.service.PrescriptionService;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Consomme les événements de reservation-service (file {@code prescription.reservation-events}) :
 * <ul>
 *     <li>{@code reservation.accepted} : la quantité est imputée sur l'ordonnance validée du patient ;</li>
 *     <li>{@code reservation.cancelled} / {@code reservation.expired} : la quantité est rendue à l'ordonnance.</li>
 * </ul>
 * Les messages illisibles ou incomplets sont ignorés (journalisés) pour ne pas bloquer la file.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class ReservationEventsListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventsListener.class);

    private final PrescriptionService service;
    private final JsonMapper json;
    private final MessageCaller caller;

    public ReservationEventsListener(PrescriptionService service, JsonMapper json, MessageCaller caller) {
        this.service = service;
        this.json = json;
        this.caller = caller;
    }

    @RabbitListener(queues = RabbitConfig.RESERVATION_QUEUE)
    public void onReservationEvent(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        // un jeton dépasse 1024 octets : le client RabbitMQ le livre alors en LongString, pas en String
        Object authorization = message.getMessageProperties().getHeader(HttpHeaders.AUTHORIZATION);
        caller.runAs(routingKey, authorization == null ? null : authorization.toString(),
                () -> handle(routingKey, new String(message.getBody(), StandardCharsets.UTF_8)));
    }

    /** Traitement séparé de l'API AMQP pour être testable sans broker. */
    public void handle(String routingKey, String body) {
        Map<?, ?> event;
        try {
            event = json.readValue(body, Map.class);
        } catch (RuntimeException unreadable) {
            log.warn("Événement {} ignoré : corps illisible", routingKey);
            return;
        }
        Long reservationId = asLong(event.get("reservationId"));
        if (reservationId == null) {
            log.warn("Événement {} ignoré : reservationId absent", routingKey);
            return;
        }
        if (PrescriptionEvents.RESERVATION_ACCEPTED.equals(routingKey)) {
            Long pharmacyId = asLong(event.get("pharmacyId"));
            Long drugId = asLong(event.get("drugId"));
            Long quantity = asLong(event.get("quantity"));
            Object patient = event.get("patientKeycloakId");
            if (pharmacyId == null || drugId == null || quantity == null || patient == null) {
                log.warn("reservation.accepted {} ignoré : champs manquants", reservationId);
                return;
            }
            service.onReservationAccepted(reservationId, patient.toString(), pharmacyId, drugId, quantity.intValue());
        } else {
            service.onReservationReleased(reservationId);
        }
    }

    private static Long asLong(Object value) {
        return value instanceof Number n ? n.longValue() : null;
    }
}
