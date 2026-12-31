package tn.esprit.pharmap.prescription.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.security.TokenRelay;

import java.nio.charset.StandardCharsets;

/**
 * Publication réelle vers l'exchange topic {@code pharmap.events} (messages JSON persistants).
 * Le jeton de l'utilisateur est propagé dans l'en-tête {@code Authorization} de chaque message.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbit;

    public RabbitEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void publish(String routingKey, String jsonPayload) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding(StandardCharsets.UTF_8.name());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        TokenRelay.currentAuthorization()
                .ifPresent(authorization -> props.setHeader(HttpHeaders.AUTHORIZATION, authorization));
        rabbit.send(RabbitConfig.EXCHANGE, routingKey, new Message(jsonPayload.getBytes(StandardCharsets.UTF_8), props));
    }
}
