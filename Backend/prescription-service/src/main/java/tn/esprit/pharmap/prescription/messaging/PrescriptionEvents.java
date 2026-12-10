package tn.esprit.pharmap.prescription.messaging;

import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Clés de routage et contenu des événements publiés / consommés par prescription-service. */
public final class PrescriptionEvents {

    // ---- publiés ----
    public static final String SUBMITTED = "prescription.submitted";
    public static final String VALIDATED = "prescription.validated";
    public static final String REJECTED = "prescription.rejected";
    public static final String USED = "prescription.used";
    public static final String EXPIRED = "prescription.expired";

    // ---- consommés (publiés par reservation-service) ----
    public static final String RESERVATION_ACCEPTED = "reservation.accepted";
    public static final String RESERVATION_CANCELLED = "reservation.cancelled";
    public static final String RESERVATION_EXPIRED = "reservation.expired";

    private PrescriptionEvents() {
    }

    /** Événement applicatif publié pendant la transaction et relayé vers RabbitMQ après le commit. */
    public record Outgoing(String routingKey, Map<String, Object> payload) {
    }

    public static Outgoing of(String routingKey, Prescription p, Instant occurredAt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prescriptionId", p.getId());
        body.put("patientKeycloakId", p.getPatientKeycloakId());
        body.put("pharmacyId", p.getPharmacyId());
        body.put("status", p.getStatus().name());
        body.put("expiryDate", p.getExpiryDate().toString());
        if (p.getRejectionReason() != null) {
            body.put("rejectionReason", p.getRejectionReason());
        }
        body.put("lines", lines(p.getLines()));
        body.put("occurredAt", occurredAt.toString());
        return new Outgoing(routingKey, body);
    }

    private static List<Map<String, Object>> lines(List<PrescriptionLine> lines) {
        return lines.stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("drugId", l.getDrugId());
            m.put("drugName", l.getDrugName());
            m.put("quantity", l.getQuantity());
            m.put("reservedQuantity", l.getReservedQuantity());
            return m;
        }).toList();
    }
}
