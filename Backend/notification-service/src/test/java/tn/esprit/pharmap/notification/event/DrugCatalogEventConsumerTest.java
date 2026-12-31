package tn.esprit.pharmap.notification.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import tn.esprit.pharmap.notification.entity.Alert;
import tn.esprit.pharmap.notification.entity.NotificationType;
import tn.esprit.pharmap.notification.repository.AlertRepository;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DrugCatalogEventConsumerTest {

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private EventLogRepository eventLogRepository;

    private DrugCatalogEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new DrugCatalogEventConsumer(
                new ObjectMapper(), alertRepository, notificationRepository, eventLogRepository);
    }

    @Test
    void priceReductionCreatesNotificationForActiveDrugSubscribers() {
        Alert alert = Alert.builder()
                .id("alert-1")
                .patientId("patient-1")
                .drugId(7L)
                .active(true)
                .build();
        when(eventLogRepository.existsById("event-1")).thenReturn(false);
        when(alertRepository.findByDrugIdAndActiveTrue(7L)).thenReturn(List.of(alert));

        consumer.consume(message("""
                {
                  "eventId": "event-1",
                  "eventType": "drug.price.changed",
                  "drugId": 7,
                  "brandName": "Doliprane",
                  "previousPrice": 5.00,
                  "price": 4.50
                }
                """));

        verify(notificationRepository).save(argThat(notification ->
                notification.getUserId().equals("patient-1")
                        && notification.getType() == NotificationType.PRICE_DROP
                        && notification.getMessage().contains("4.5")));
        verify(eventLogRepository).save(argThat(eventLog -> eventLog.getId().equals("event-1")));
    }

    private Message message(String json) {
        return MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8)).build();
    }
}
