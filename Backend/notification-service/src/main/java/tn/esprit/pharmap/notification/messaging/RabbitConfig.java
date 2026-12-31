package tn.esprit.pharmap.notification.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
	public static final String EXCHANGE = "pharmap.events";
	public static final String QUEUE = "notification.events";

	@Bean
	TopicExchange pharmapEventsExchange() {
		return new TopicExchange(EXCHANGE, true, false);
	}

	@Bean
	Queue notificationEventsQueue() {
		return new Queue(QUEUE, true);
	}

	@Bean
	Binding notificationEventsBinding(TopicExchange pharmapEventsExchange,
									  Queue notificationEventsQueue) {
		return BindingBuilder.bind(notificationEventsQueue)
			.to(pharmapEventsExchange).with("#");
	}

	@Bean
	JacksonJsonMessageConverter messageConverter() {
		return new JacksonJsonMessageConverter();
	}
}
