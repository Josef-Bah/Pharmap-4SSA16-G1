package tn.esprit.pharmap.prescription.messaging;

import com.rabbitmq.client.impl.LongStringHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.pharmap.prescription.service.PrescriptionService;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ReservationEventsListenerTest {

    private PrescriptionService service;
    private ReservationEventsListener listener;

    @BeforeEach
    void setUp() {
        service = mock(PrescriptionService.class);
        listener = new ReservationEventsListener(service, JsonMapper.builder().build(), mock(MessageCaller.class));
    }

    @Test
    void acceptedReservationIsAllocatedOnThePrescription() {
        listener.handle("reservation.accepted", """
                {"reservationId":100,"patientKeycloakId":"patient-1","pharmacyId":3,"drugId":10,"quantity":2,
                 "status":"ACCEPTED","occurredAt":"2026-12-10T10:00:00Z"}""");
        verify(service).onReservationAccepted(100L, "patient-1", 3L, 10L, 2);
    }

    @Test
    void cancelledAndExpiredReservationsAreReleased() {
        listener.handle("reservation.cancelled", "{\"reservationId\":100}");
        listener.handle("reservation.expired", "{\"reservationId\":101}");
        verify(service).onReservationReleased(100L);
        verify(service).onReservationReleased(101L);
    }

    @Test
    void unreadableOrIncompleteMessagesAreIgnored() {
        listener.handle("reservation.accepted", "pas du json");
        listener.handle("reservation.accepted", "{\"reservationId\":100}");
        listener.handle("reservation.cancelled", "{}");
        verify(service, never()).onReservationAccepted(anyLong(), anyString(), anyLong(), anyLong(), anyInt());
        verify(service, never()).onReservationReleased(anyLong());
    }

    /** Un vrai jeton Keycloak dépasse 1024 octets : l'en-tête arrive alors en LongString et non en String. */
    @Test
    void aLongTokenIsReadFromTheMessage() {
        MessageCaller caller = mock(MessageCaller.class);
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey("reservation.accepted");
        properties.setHeader("Authorization", LongStringHelper.asLongString("Bearer long-jeton"));

        new ReservationEventsListener(service, JsonMapper.builder().build(), caller)
                .onReservationEvent(new Message("{}".getBytes(), properties));

        verify(caller).runAs(eq("reservation.accepted"), eq("Bearer long-jeton"), any());
    }
}
