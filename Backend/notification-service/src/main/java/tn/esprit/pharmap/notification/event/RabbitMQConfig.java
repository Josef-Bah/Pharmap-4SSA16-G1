package tn.esprit.pharmap.notification.event;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String PHARMAP_EVENTS_EXCHANGE = "pharmap.events";
    public static final String DRUG_CATALOG_EVENTS_QUEUE = "notification.drug-catalog.events";
    public static final String DEAD_LETTER_EXCHANGE = "pharmap.events.dlx";
    public static final String DEAD_LETTER_QUEUE = "notification.drug-catalog.events.dlq";

    @Bean
    public TopicExchange pharmapEventsExchange() {
        return new TopicExchange(PHARMAP_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue drugCatalogEventsQueue() {
        return QueueBuilder.durable(DRUG_CATALOG_EVENTS_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding drugCatalogEventsBinding(Queue drugCatalogEventsQueue, TopicExchange pharmapEventsExchange) {
        return BindingBuilder.bind(drugCatalogEventsQueue).to(pharmapEventsExchange).with("drug.#");
    }

    @Bean
    public DirectExchange pharmapEventsDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue drugCatalogEventsDeadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding drugCatalogEventsDeadLetterBinding(
            Queue drugCatalogEventsDeadLetterQueue,
            DirectExchange pharmapEventsDeadLetterExchange) {
        return BindingBuilder.bind(drugCatalogEventsDeadLetterQueue)
                .to(pharmapEventsDeadLetterExchange)
                .with(DEAD_LETTER_QUEUE);
    }
}
