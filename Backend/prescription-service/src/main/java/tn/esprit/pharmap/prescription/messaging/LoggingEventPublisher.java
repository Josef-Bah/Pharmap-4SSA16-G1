package tn.esprit.pharmap.prescription.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Publication « à blanc » quand RabbitMQ n'est pas branché ({@code pharmap.messaging.enabled=false}) :
 * l'événement est seulement journalisé, le service reste utilisable seul.
 */
@Component
@ConditionalOnProperty(name = "pharmap.messaging.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(String routingKey, String jsonPayload) {
        log.info("[événement local] {} -> {}", routingKey, jsonPayload);
    }
}
