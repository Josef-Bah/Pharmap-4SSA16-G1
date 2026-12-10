package tn.esprit.pharmap.prescription.messaging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.pharmap.prescription.service.PrescriptionService;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ReservationEventsListenerTest {

    private PrescriptionService service;
    private ReservationEventsListener listener;

    @BeforeEach
    void setUp() {
        service = mock(PrescriptionService.class);
        listener = new ReservationEventsListener(service, JsonMapper.builder().build());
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
}
