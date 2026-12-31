package tn.esprit.pharmap.notification.event;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.entity.EventLog;
import tn.esprit.pharmap.notification.entity.Notification;
import tn.esprit.pharmap.notification.entity.NotificationType;
import tn.esprit.pharmap.notification.repository.AlertRepository;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "pharmap.messaging.consumer.enabled", havingValue = "true", matchIfMissing = true)
public class DrugCatalogEventConsumer {

    private final ObjectMapper objectMapper;
    private final AlertRepository alertRepository;
    private final NotificationRepository notificationRepository;
    private final EventLogRepository eventLogRepository;

    @RabbitListener(queues = RabbitMQConfig.DRUG_CATALOG_EVENTS_QUEUE)
    public void consume(Message message) {
        PharmapEvent event;
        try {
            event = objectMapper.readValue(message.getBody(), PharmapEvent.class);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Invalid Pharmap event JSON", exception);
        }
        if (event.eventId() == null || event.eventType() == null || event.drugId() == null) {
            throw new IllegalArgumentException("Pharmap event is missing its id, type, or drug id");
        }
        if (eventLogRepository.existsById(event.eventId())) {
            log.info("Ignoring duplicate Pharmap event {}", event.eventId());
            return;
        }

        List<Alert> subscribers = alertRepository.findByDrugIdAndActiveTrue(event.drugId());
        switch (event.eventType()) {
            case "drug.withdrawn" -> notifySubscribers(
                    subscribers, event, NotificationType.DRUG_WITHDRAWN,
                    "Medicine withdrawn",
                    event.brandName() + " has been withdrawn from the catalog.");
            case "drug.price.changed" -> {
                if (event.previousPrice() == null || event.price() == null) {
                    throw new IllegalArgumentException("Price-change event must include old and new prices");
                }
                if (event.price().compareTo(event.previousPrice()) < 0) {
                    notifySubscribers(
                            subscribers, event, NotificationType.PRICE_DROP,
                            "Medicine price reduced",
                            event.brandName() + " is now " + event.price() + ".");
                }
            }
            case "drug.equivalence.declared" -> {
                if (event.equivalentDrugId() == null || event.equivalentBrandName() == null) {
                    throw new IllegalArgumentException("Equivalence event must include the equivalent medicine");
                }
                notifySubscribers(
                        subscribers, event, NotificationType.GENERIC_AVAILABLE,
                        "Generic alternative available",
                        event.equivalentBrandName() + " is now listed as an equivalent for " + event.brandName() + ".");
            }
            case "drug.created" -> log.info("Catalog creation event {} received for drug {}", event.eventId(), event.drugId());
            default -> throw new IllegalArgumentException("Unsupported Pharmap event type: " + event.eventType());
        }

        Map<String, Object> payload = objectMapper.convertValue(event, new TypeReference<>() {});
        eventLogRepository.save(EventLog.builder()
                .id(event.eventId())
                .source("drug-catalog-service")
                .eventType(event.eventType())
                .payload(payload)
                .build());
    }

    private void notifySubscribers(
            List<Alert> subscribers,
            PharmapEvent event,
            NotificationType type,
            String title,
            String text) {
        for (Alert alert : subscribers) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("eventId", event.eventId());
            payload.put("drugId", event.drugId());
            payload.put("brandName", event.brandName());
            payload.put("eventType", event.eventType());
            if (event.previousPrice() != null) {
                payload.put("previousPrice", event.previousPrice());
            }
            if (event.price() != null) {
                payload.put("price", event.price());
            }
            if (event.equivalentDrugId() != null) {
                payload.put("equivalentDrugId", event.equivalentDrugId());
                payload.put("equivalentBrandName", event.equivalentBrandName());
            }

            notificationRepository.save(Notification.builder()
                    .id(event.eventId() + ":" + alert.getId())
                    .userId(alert.getPatientId())
                    .type(type)
                    .title(title)
                    .message(text)
                    .payload(payload)
                    .build());
        }
    }
}
