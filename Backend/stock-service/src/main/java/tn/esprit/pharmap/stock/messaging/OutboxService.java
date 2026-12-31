package tn.esprit.pharmap.stock.messaging;

import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.domain.OutboxEvent;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.repository.OutboxEventRepository;
import tn.esprit.pharmap.stock.security.BearerTokens;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Enregistre un événement dans la table outbox. À appeler DANS la transaction qui modifie
 * le stock : l'événement et la modification sont validés (ou annulés) ensemble.
 */
@Component
public class OutboxService {

    private final OutboxEventRepository repository;
    private final JsonMapper json;
    private final Clock clock;

    public OutboxService(OutboxEventRepository repository, JsonMapper json, Clock clock) {
        this.repository = repository;
        this.json = json;
        this.clock = clock;
    }

    public void record(String routingKey, StockItem item) {
        Instant now = Instant.now(clock);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("type", routingKey);
        payload.put("pharmacyId", item.getPharmacyId());
        payload.put("drugId", item.getDrugId());
        payload.put("quantity", item.getQuantity());
        payload.put("available", item.available());
        payload.put("lowStockThreshold", item.getLowStockThreshold());
        payload.put("occurredAt", now.toString());
        repository.save(new OutboxEvent(routingKey, json.writeValueAsString(payload), now,
                BearerTokens.current().orElse(null)));
    }
}
