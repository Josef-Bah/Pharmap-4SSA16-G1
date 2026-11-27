package tn.esprit.pharmap.pharmacy.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    /** Shared topic exchange of all Pharmap services (durable, not auto-delete). */
    public static final String EXCHANGE = "pharmap.events";
    public static final String DUTY_CHANGED_KEY = "pharmacy.duty.changed";

    @Bean
    TopicExchange pharmapEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** Events travel as JSON so that consumers written in any technology can read them. */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
