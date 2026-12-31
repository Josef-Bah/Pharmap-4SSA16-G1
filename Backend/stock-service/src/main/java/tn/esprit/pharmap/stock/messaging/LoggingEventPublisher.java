package tn.esprit.pharmap.stock.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Publication « à blanc » utilisée tant que RabbitMQ n'est pas branché
 * ({@code pharmap.messaging.enabled=false}, valeur par défaut) : l'événement est journalisé.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(String routingKey, String jsonPayload, String bearerToken) {
        log.info("[événement local] {} -> {}", routingKey, jsonPayload);
    }
}
