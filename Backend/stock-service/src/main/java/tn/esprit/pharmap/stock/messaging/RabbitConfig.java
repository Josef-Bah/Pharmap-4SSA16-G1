package tn.esprit.pharmap.stock.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologie RabbitMQ, déclarée uniquement quand {@code pharmap.messaging.enabled=true}. */
@Configuration
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class RabbitConfig {

    public static final String EXCHANGE = "pharmap.events";
    public static final String RESERVATION_QUEUE = "stock.reservation-events";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue reservationEventsQueue() {
        return new Queue(RESERVATION_QUEUE, true);
    }

    @Bean
    Binding cancelledBinding(Queue reservationEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(reservationEventsQueue).to(eventsExchange).with("reservation.cancelled");
    }

    @Bean
    Binding expiredBinding(Queue reservationEventsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(reservationEventsQueue).to(eventsExchange).with("reservation.expired");
    }
}
