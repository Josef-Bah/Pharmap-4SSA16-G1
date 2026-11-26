package tn.esprit.pharmap.stock.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.service.StockService;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Consomme {@code reservation.cancelled} et {@code reservation.expired} publiés par
 * reservation-service et libère le stock bloqué. Le traitement est idempotent : un message
 * rejoué ou une réservation inconnue sont ignorés sans erreur.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class ReservationEventsListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventsListener.class);

    private final StockService stock;
    private final JsonMapper json;

    public ReservationEventsListener(StockService stock, JsonMapper json) {
        this.stock = stock;
        this.json = json;
    }

    @RabbitListener(queues = RabbitConfig.RESERVATION_QUEUE)
    public void onReservationEvent(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        Long reservationId = extractReservationId(new String(message.getBody(), StandardCharsets.UTF_8));
        if (reservationId == null) {
            log.warn("Événement {} ignoré : reservationId absent ou illisible", routingKey);
            return;
        }
        HoldStatus closing = "reservation.expired".equals(routingKey) ? HoldStatus.EXPIRED : HoldStatus.RELEASED;
        stock.releaseFromEvent(reservationId, closing);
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
