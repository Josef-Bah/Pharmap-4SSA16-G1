package tn.esprit.pharmap.stock.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.domain.OutboxEvent;
import tn.esprit.pharmap.stock.repository.OutboxEventRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Relais de l'outbox : publie les événements en attente, dans l'ordre. Si le broker est
 * indisponible, il s'arrête au premier échec et réessaie au passage suivant ; rien n'est perdu.
 * La remise est « au moins une fois » : les consommateurs doivent être idempotents.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 50;

    private final OutboxEventRepository repository;
    private final EventPublisher publisher;
    private final Clock clock;

    public OutboxRelay(OutboxEventRepository repository, EventPublisher publisher, Clock clock) {
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${pharmap.outbox.poll-ms:2000}")
    public void relay() {
        publishPending();
    }

    /** @return nombre d'événements publiés pendant ce passage */
    public int publishPending() {
        List<OutboxEvent> batch = repository.findByPublishedAtIsNullOrderByIdAsc(PageRequest.of(0, BATCH_SIZE));
        int published = 0;
        for (OutboxEvent event : batch) {
            event.setAttempts(event.getAttempts() + 1);
            try {
                publisher.publish(event.getRoutingKey(), event.getPayload(), event.getBearerToken());
                event.setPublishedAt(Instant.now(clock));
                event.setBearerToken(null);     // un jeton ne reste pas en base une fois transmis
                repository.save(event);
                published++;
            } catch (RuntimeException failure) {
                repository.save(event);
                log.warn("Publication de l'événement {} ({}) impossible, nouvel essai plus tard : {}",
                        event.getId(), event.getRoutingKey(), failure.toString());
                break;
            }
        }
        return published;
    }
}
