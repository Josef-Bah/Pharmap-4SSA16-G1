package tn.esprit.pharmap.notification.config;

import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.stream.Stream;

/** One durable queue for all events: while this service is down they wait there, none is lost. */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pharmap.events";
    public static final String QUEUE = "notification.events";
    /** Messages that still fail after the retries, kept for analysis instead of blocking the queue. */
    public static final String DEAD_LETTER_QUEUE = "notification.events.dlq";

    private static final List<String> KEYS =
            List.of("stock.*", "reservation.*", "prescription.*", "pharmacy.duty.changed", "drug.#");

    @Bean
    TopicExchange pharmapEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue notificationQueue() {
        // "" is RabbitMQ's default exchange: it delivers to the queue named by the routing key
        return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Queue deadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    Declarables notificationBindings(Queue notificationQueue, TopicExchange pharmapEventsExchange) {
        Stream<Binding> bindings = KEYS.stream()
                .map(key -> BindingBuilder.bind(notificationQueue).to(pharmapEventsExchange).with(key));
        return new Declarables(bindings.toList());
    }
}
