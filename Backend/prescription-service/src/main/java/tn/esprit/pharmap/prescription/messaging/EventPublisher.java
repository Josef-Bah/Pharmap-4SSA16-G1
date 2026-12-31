package tn.esprit.pharmap.prescription.messaging;

/** Port de publication des événements métier (RabbitMQ en production, journal en développement). */
public interface EventPublisher {

    /**
     * @param routingKey  clé de routage, par exemple {@code prescription.validated}
     * @param jsonPayload corps de l'événement au format JSON
     */
    void publish(String routingKey, String jsonPayload);
}
