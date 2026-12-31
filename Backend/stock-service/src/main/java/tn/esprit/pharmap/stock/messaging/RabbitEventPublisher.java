package tn.esprit.pharmap.stock.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.security.BearerTokens;

import java.nio.charset.StandardCharsets;

/** Publication réelle vers l'exchange {@code pharmap.events} (messages JSON persistants). */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "true")
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbit;

    public RabbitEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void publish(String routingKey, String jsonPayload, String bearerToken) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding(StandardCharsets.UTF_8.name());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        if (bearerToken != null) {
            // Appel asynchrone : le jeton voyage dans l'en-tête du message, comme dans une requête HTTP
            props.setHeader(HttpHeaders.AUTHORIZATION, BearerTokens.PREFIX + bearerToken);
        }
        rabbit.send(RabbitConfig.EXCHANGE, routingKey, new Message(jsonPayload.getBytes(StandardCharsets.UTF_8), props));
    }
}
