package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.client.DrugClient;
import tn.esprit.pharmap.notification.client.PharmacyClient;
import tn.esprit.pharmap.notification.client.PharmacyClient.Pharmacy;
import tn.esprit.pharmap.notification.event.IncomingEvent;
import tn.esprit.pharmap.notification.model.Alert;
import tn.esprit.pharmap.notification.model.EventLog;
import tn.esprit.pharmap.notification.model.Notification;
import tn.esprit.pharmap.notification.model.Recipient;
import tn.esprit.pharmap.notification.repository.AlertRepository;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Decides who must be told what for each event, and keeps a trace of every event. */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventService {

    private final AlertRepository alerts;
    private final NotificationRepository notifications;
    private final EventLogRepository eventLog;
    private final PharmacyClient pharmacies;
    private final DrugClient drugs;

    /**
     * The log is written last and the notification ids derive from the event id: if the service stops halfway,
     * the redelivered message completes the work without creating duplicates.
     */
    public void handle(IncomingEvent event) {
        if (eventLog.existsById(event.id())) {
            log.info("Event {} already handled, ignored", event.id());
            return;
        }
        Map<String, Text> messages = messagesFor(event);
        Instant now = Instant.now();
        notifications.saveAll(messages.entrySet().stream()
                .map(e -> new Notification(event.id() + ":" + e.getKey(), e.getKey(), event.type(),
                        e.getValue().title(), e.getValue().message(), event.payload(), false, now))
                .toList());
        eventLog.save(new EventLog(event.id(), event.type(), event.author(), event.payload(), messages.size(), now));
        log.info("Event {} by {}: {} notification(s)", event.type(), event.author(), messages.size());
    }

    /** Recipient to text. An event that concerns nobody gives an empty map. */
    private Map<String, Text> messagesFor(IncomingEvent event) {
        return switch (event.type()) {
            case "stock.replenished" -> backInStock(event);
            case "stock.out" -> toPharmacy(event, new Text("Rupture de stock", drug(event) + " n'est plus disponible dans votre pharmacie."));
            case "stock.low" -> toPharmacy(event, new Text("Stock bas", "Il reste " + event.text("available") + " unité(s) de " + drug(event) + "."));
            case "reservation.created" -> toPharmacy(event, new Text("Nouvelle réservation", reservation(event) + " à traiter."));
            case "reservation.accepted" -> toPatient(event, new Text("Réservation acceptée",
                    reservation(event) + " vous attend à " + pharmacy(event).name() + "."));
            case "reservation.cancelled" -> toBoth(event, new Text("Réservation annulée", reservation(event) + " a été annulée."));
            case "reservation.expired" -> toBoth(event, new Text("Réservation expirée", reservation(event) + " n'a pas été retirée à temps."));
            case "prescription.submitted" -> toPharmacy(event, new Text("Nouvelle ordonnance", prescription(event) + " à valider."));
            case "prescription.validated" -> toPatient(event, new Text("Ordonnance validée",
                    prescription(event) + " a été validée par " + pharmacy(event).name() + "."));
            case "prescription.rejected" -> toPatient(event, new Text("Ordonnance refusée", prescription(event) + " a été refusée"
                    + (event.text("rejectionReason") == null ? "." : " : " + event.text("rejectionReason"))));
            case "prescription.expired" -> toPatient(event, new Text("Ordonnance expirée", prescription(event) + " a expiré."));
            case "pharmacy.duty.changed" -> dutyChanged(event);
            case "drug.withdrawn" -> toSubscribers(event, new Text("Médicament retiré", drug(event) + " a été retiré du catalogue."));
            case "drug.equivalence.declared" -> toSubscribers(event, new Text("Équivalent disponible",
                    event.text("equivalentBrandName") + " est un équivalent de " + drug(event) + "."));
            case "drug.price.changed" -> priceDropped(event)
                    ? toSubscribers(event, new Text("Baisse de prix", drug(event) + " coûte maintenant " + event.text("price") + " DT."))
                    : Map.of();
            default -> Map.of();
        };
    }

    private Map<String, Text> backInStock(IncomingEvent event) {
        List<Alert> subscribers = alerts.findByDrugId(event.number("drugId"));
        if (subscribers.isEmpty()) {
            return Map.of();
        }
        Pharmacy pharmacy = pharmacy(event);
        Text text = new Text("De retour en stock", drug(event) + " est disponible à " + pharmacy.name()
                + (pharmacy.city() == null ? "." : " (" + pharmacy.city() + ")."));
        return toPatients(subscribers.stream().filter(alert -> alert.covers(pharmacy.city())), text);
    }

    private Map<String, Text> dutyChanged(IncomingEvent event) {
        String period = "du " + event.text("startDate") + " au " + event.text("endDate");
        Text text = "REMOVED".equals(event.text("action"))
                ? new Text("Garde annulée", event.text("pharmacyName") + " n'est plus de garde " + period + ".")
                : new Text("Pharmacie de garde", event.text("pharmacyName") + " est de garde " + period + ".");
        Map<String, Text> result = new LinkedHashMap<>(toPharmacy(event, text));
        result.putAll(toPatients(alerts.findByCityIgnoreCase(event.text("city")).stream(), text));
        return result;
    }

    private Map<String, Text> toSubscribers(IncomingEvent event, Text text) {
        return toPatients(alerts.findByDrugId(event.number("drugId")).stream(), text);
    }

    /** Several alerts of one patient give a single notification. */
    private static Map<String, Text> toPatients(Stream<Alert> subscribers, Text text) {
        return subscribers.map(alert -> Recipient.user(alert.patientId())).distinct()
                .collect(Collectors.toMap(recipient -> recipient, recipient -> text));
    }

    private static Map<String, Text> toPatient(IncomingEvent event, Text text) {
        return Map.of(Recipient.user(required(event, "patientKeycloakId")), text);
    }

    private static Map<String, Text> toPharmacy(IncomingEvent event, Text text) {
        return Map.of(Recipient.pharmacy(Long.valueOf(required(event, "pharmacyId"))), text);
    }

    private static Map<String, Text> toBoth(IncomingEvent event, Text text) {
        Map<String, Text> result = new LinkedHashMap<>(toPatient(event, text));
        result.putAll(toPharmacy(event, text));
        return result;
    }

    private static String required(IncomingEvent event, String field) {
        String value = event.text(field);
        if (value == null) {
            throw new IllegalArgumentException("Event " + event.type() + " without " + field);
        }
        return value;
    }

    private static boolean priceDropped(IncomingEvent event) {
        String before = event.text("previousPrice");
        String after = event.text("price");
        return before != null && after != null && new BigDecimal(after).compareTo(new BigDecimal(before)) < 0;
    }

    private Pharmacy pharmacy(IncomingEvent event) {
        return pharmacies.get(event.number("pharmacyId"));
    }

    /** Name given by the event, else by the catalogue, else by a subscriber's alert, else the number. */
    private String drug(IncomingEvent event) {
        Long id = event.number("drugId");
        return Stream.<Supplier<String>>of(
                        () -> event.text("brandName"),
                        () -> drugs.get(id, event.authorization()).brandName(),
                        () -> alerts.findByDrugId(id).stream().map(Alert::drugName).filter(Objects::nonNull).findFirst().orElse(null))
                .map(Supplier::get)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("Médicament n°" + id);
    }

    private String reservation(IncomingEvent event) {
        return "La réservation n°" + event.text("reservationId") + " (" + event.text("quantity") + " × " + drug(event) + ")";
    }

    private static String prescription(IncomingEvent event) {
        return "L'ordonnance n°" + event.text("prescriptionId");
    }

    private record Text(String title, String message) {
    }
}
