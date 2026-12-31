package tn.esprit.pharmap.prescription.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du service, déclarée uniquement quand {@code pharmap.messaging.enabled=true}.
 * <ul>
 *     <li>publie sur l'exchange topic {@code pharmap.events} : {@code prescription.*} ;</li>
 *     <li>consomme dans sa propre file {@code prescription.reservation-events} les événements
 *     {@code reservation.accepted}, {@code reservation.cancelled} et {@code reservation.expired}.</li>
 * </ul>
 */
@Configuration
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class RabbitConfig {

    public static final String EXCHANGE = "pharmap.events";
    public static final String RESERVATION_QUEUE = "prescription.reservation-events";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue reservationEventsQueue() {
        return new Queue(RESERVATION_QUEUE, true);
    }

    @Bean
    Binding acceptedBinding(Queue reservationEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(reservationEventsQueue).to(eventsExchange).with(PrescriptionEvents.RESERVATION_ACCEPTED);
    }

    @Bean
    Binding cancelledBinding(Queue reservationEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(reservationEventsQueue).to(eventsExchange).with(PrescriptionEvents.RESERVATION_CANCELLED);
    }

    @Bean
    Binding expiredBinding(Queue reservationEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(reservationEventsQueue).to(eventsExchange).with(PrescriptionEvents.RESERVATION_EXPIRED);
    }
}
