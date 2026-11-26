package tn.esprit.pharmap.stock.messaging;

/** Port de publication des événements métier (RabbitMQ en production, journal en développement). */
public interface EventPublisher {

    /**
     * @param routingKey clé de routage, par exemple {@code stock.replenished}
     * @param jsonPayload corps de l'événement au format JSON
     * @throws RuntimeException si l'événement n'a pas pu être remis au broker
     */
    void publish(String routingKey, String jsonPayload);
}
