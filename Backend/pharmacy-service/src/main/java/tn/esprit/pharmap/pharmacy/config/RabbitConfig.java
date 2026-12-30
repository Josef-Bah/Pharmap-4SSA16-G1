package tn.esprit.pharmap.pharmacy.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.amqp.autoconfigure.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tn.esprit.pharmap.pharmacy.security.TokenRelayPostProcessor;

@Configuration
public class RabbitConfig {

    /** Shared topic exchange of all Pharmap services (durable, not auto-delete). */
    public static final String EXCHANGE = "pharmap.events";
    public static final String DUTY_CHANGED_KEY = "pharmacy.duty.changed";
    public static final String DUTY_AUDIT_QUEUE = "pharmacy.duty-audit";

    @Bean
    TopicExchange pharmapEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue dutyAuditQueue() {
        return new Queue(DUTY_AUDIT_QUEUE, true);
    }

    @Bean
    Binding dutyAuditBinding(Queue dutyAuditQueue, TopicExchange pharmapEventsExchange) {
        return BindingBuilder.bind(dutyAuditQueue).to(pharmapEventsExchange).with(DUTY_CHANGED_KEY);
    }

    /** Events travel as JSON so that consumers written in any technology can read them. */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    /** Every message carries the token of the user who caused it. */
    @Bean
    RabbitTemplateCustomizer tokenRelay() {
        return template -> template.addBeforePublishPostProcessors(new TokenRelayPostProcessor());
    }
}
