package tn.esprit.pharmap.prescription.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Relaie vers le broker les événements métier, <strong>uniquement après le commit</strong> de la transaction :
 * aucun message n'annonce une validation qui aurait finalement été annulée (rollback).
 * Une panne du broker est journalisée sans faire échouer l'action de l'utilisateur, déjà enregistrée.
 */
@Component
public class EventRelay {

    private static final Logger log = LoggerFactory.getLogger(EventRelay.class);

    private final EventPublisher publisher;
    private final JsonMapper json;

    public EventRelay(EventPublisher publisher, JsonMapper json) {
        this.publisher = publisher;
        this.json = json;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void relay(PrescriptionEvents.Outgoing event) {
        try {
            publisher.publish(event.routingKey(), json.writeValueAsString(event.payload()));
            log.info("Événement {} publié pour l'ordonnance {}", event.routingKey(), event.payload().get("prescriptionId"));
        } catch (RuntimeException e) {
            log.error("Publication de {} impossible : {}", event.routingKey(), e.toString());
        }
    }
}
