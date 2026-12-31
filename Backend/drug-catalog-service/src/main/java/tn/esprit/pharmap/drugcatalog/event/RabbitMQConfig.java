package tn.esprit.pharmap.drugcatalog.event;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public TopicExchange pharmapEventsExchange() {
        return new TopicExchange("pharmap.events", true, false);
    }
}
