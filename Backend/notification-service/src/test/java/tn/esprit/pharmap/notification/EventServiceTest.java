package tn.esprit.pharmap.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.esprit.pharmap.notification.client.DrugClient;
import tn.esprit.pharmap.notification.client.PharmacyClient;
import tn.esprit.pharmap.notification.event.IncomingEvent;
import tn.esprit.pharmap.notification.model.Alert;
import tn.esprit.pharmap.notification.model.Notification;
import tn.esprit.pharmap.notification.repository.AlertRepository;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;
import tn.esprit.pharmap.notification.service.EventService;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventServiceTest {

    private final AlertRepository alerts = mock();
    private final NotificationRepository notifications = mock();
    private final EventLogRepository eventLog = mock();
    private final PharmacyClient pharmacies = mock();
    private final DrugClient drugs = mock();
    private final EventService service = new EventService(alerts, notifications, eventLog, pharmacies, drugs);

    @BeforeEach
    void directory() {
        when(pharmacies.get(1L)).thenReturn(new PharmacyClient.Pharmacy("Pharmacie Lafayette", "Tunis"));
        when(drugs.get(any(), any())).thenReturn(new DrugClient.Drug("Doliprane"));
    }

    @Test
    void backInStockTellsOnlySubscribersOfThatCity() {
        when(alerts.findByDrugId(7L)).thenReturn(List.of(alert("ana", "tunis"), alert("bob", "Sfax"), alert("eve", null)));

        List<Notification> sent = handle("stock.replenished", Map.of("pharmacyId", 1, "drugId", 7));

        assertThat(sent).extracting(Notification::recipient).containsExactlyInAnyOrder("user:ana", "user:eve");
        assertThat(sent.getFirst().message()).isEqualTo("Doliprane est disponible à Pharmacie Lafayette (Tunis).");
    }

    @Test
    void severalAlertsOfOnePatientGiveOneNotification() {
        when(alerts.findByDrugId(7L)).thenReturn(List.of(alert("ana", "Tunis"), alert("ana", null)));

        assertThat(handle("stock.replenished", Map.of("pharmacyId", 1, "drugId", 7))).hasSize(1);
    }

    @Test
    void unavailableServicesDegradeTheTextButKeepTheNotification() {
        when(pharmacies.get(1L)).thenReturn(new PharmacyClient.Unavailable().get(1L));
        when(drugs.get(any(), any())).thenReturn(new DrugClient.Unavailable().get(7L, null));
        when(alerts.findByDrugId(7L)).thenReturn(List.of(alert("bob", "Sfax")));

        assertThat(handle("stock.replenished", Map.of("pharmacyId", 1, "drugId", 7)))
                .extracting(Notification::message)
                .containsExactly("Médicament n°7 est disponible à la pharmacie n°1.");
    }

    @Test
    void reservationEventsReachThePatientAndThePharmacy() {
        Map<String, Object> reservation = Map.of("reservationId", 5, "patientKeycloakId", "ana", "pharmacyId", 1,
                "drugId", 7, "quantity", 2);

        assertThat(handle("reservation.created", reservation)).extracting(Notification::recipient).containsExactly("pharmacy:1");
        assertThat(handle("reservation.accepted", reservation)).extracting(Notification::message)
                .containsExactly("La réservation n°5 (2 × Doliprane) vous attend à Pharmacie Lafayette.");
        assertThat(handle("reservation.cancelled", reservation)).extracting(Notification::recipient)
                .containsExactlyInAnyOrder("user:ana", "pharmacy:1");
    }

    @Test
    void rejectedPrescriptionGivesTheReason() {
        assertThat(handle("prescription.rejected", Map.of("prescriptionId", 3, "patientKeycloakId", "ana",
                "pharmacyId", 1, "rejectionReason", "illisible")))
                .extracting(Notification::message).containsExactly("L'ordonnance n°3 a été refusée : illisible");
    }

    @Test
    void dutyChangeReachesThePharmacyAndPatientsOfItsCity() {
        when(alerts.findByCityIgnoreCase("Tunis")).thenReturn(List.of(alert("ana", "Tunis")));

        assertThat(handle("pharmacy.duty.changed", Map.of("action", "ADDED", "pharmacyId", 1, "pharmacyName", "Lafayette",
                "city", "Tunis", "startDate", "2027-01-01", "endDate", "2027-01-02")))
                .extracting(Notification::recipient).containsExactlyInAnyOrder("pharmacy:1", "user:ana");
    }

    @Test
    void onlyAPriceDropIsAnnounced() {
        when(alerts.findByDrugId(7L)).thenReturn(List.of(alert("ana", null)));

        assertThat(handle("drug.price.changed", Map.of("drugId", 7, "brandName", "X", "previousPrice", 5.5, "price", 4))).hasSize(1);
        assertThat(handle("drug.price.changed", Map.of("drugId", 7, "brandName", "X", "previousPrice", 4, "price", 5.5))).isEmpty();
    }

    @Test
    void redeliveredEventIsIgnored() {
        when(eventLog.existsById("id-1")).thenReturn(true);

        service.handle(event("id-1", "stock.out", Map.of("pharmacyId", 1, "drugId", 7)));

        verify(notifications, never()).saveAll(any());
    }

    @Test
    void incompleteEventIsRefusedAndNotLogged() {
        assertThatThrownBy(() -> service.handle(event("id-2", "reservation.accepted", Map.of("reservationId", 5, "pharmacyId", 1))))
                .hasMessageContaining("patientKeycloakId");
        verify(eventLog, never()).save(any());
    }

    @SuppressWarnings("unchecked")
    private List<Notification> handle(String type, Map<String, Object> payload) {
        org.mockito.Mockito.clearInvocations(notifications);
        service.handle(event("event-" + type, type, payload));
        ArgumentCaptor<Iterable<Notification>> sent = ArgumentCaptor.forClass(Iterable.class);
        verify(notifications).saveAll(sent.capture());
        return (List<Notification>) sent.getValue();
    }

    private static IncomingEvent event(String id, String type, Map<String, Object> payload) {
        return new IncomingEvent(id, type, payload, "test", null);
    }

    private static Alert alert(String patient, String city) {
        return new Alert(patient + city, patient, 7L, null, city, Instant.now());
    }
}
