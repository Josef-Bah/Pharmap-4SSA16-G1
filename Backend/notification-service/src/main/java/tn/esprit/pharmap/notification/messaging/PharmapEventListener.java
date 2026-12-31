package tn.esprit.pharmap.notification.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.notification.domain.AlertRepository;
import tn.esprit.pharmap.notification.domain.EventLog;
import tn.esprit.pharmap.notification.domain.EventLogRepository;
import tn.esprit.pharmap.notification.service.NotificationService;

import java.util.Map;

@Component
public class PharmapEventListener {
	private final NotificationService notificationService;
	private final AlertRepository alertRepository;
	private final EventLogRepository eventLogRepository;

	public PharmapEventListener(NotificationService notificationService,
								AlertRepository alertRepository,
								EventLogRepository eventLogRepository) {
		this.notificationService = notificationService;
		this.alertRepository = alertRepository;
		this.eventLogRepository = eventLogRepository;
	}

	@RabbitListener(queues = RabbitConfig.QUEUE)
	public void onEvent(Map<String, Object> payload,
						@Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
		eventLogRepository.save(new EventLog("rabbitmq", routingKey, payload));
		if (routingKey.startsWith("reservation.")) {
			handleReservation(routingKey, payload);
		} else if (routingKey.startsWith("prescription.")) {
			handlePrescription(routingKey, payload);
		} else if (routingKey.equals("pharmacy.duty.changed")) {
			notificationService.create(null, "PHARMACIST", routingKey,
				"Changement de garde", "Une période de garde a changé.",
				text(payload.get("pharmacyId")), payload);
		} else if (routingKey.equals("stock.replenished")) {
			handleStockReplenished(payload);
		} else if (routingKey.equals("stock.out")) {
			notificationService.create(null, "PATIENT", routingKey,
				"Rupture de stock", "Un médicament est en rupture de stock.",
				text(payload.get("drugId")), payload);
		}
	}

	private void handleReservation(String routingKey, Map<String, Object> payload) {
		String patient = text(payload.get("patientKeycloakId"));
		String status = text(payload.get("status"));
		String title = switch (routingKey) {
			case "reservation.created" -> "Réservation créée";
			case "reservation.accepted" -> "Réservation acceptée";
			case "reservation.cancelled" -> "Réservation annulée";
			case "reservation.expired" -> "Réservation expirée";
			default -> "Mise à jour de réservation";
		};
		notificationService.create(patient, null, routingKey, title,
			"Votre réservation est maintenant " + status + ".", text(payload.get("reservationId")), payload);
	}

	private void handlePrescription(String routingKey, Map<String, Object> payload) {
		String patient = text(payload.get("patientKeycloakId"));
		String title = routingKey.equals("prescription.validated")
			? "Ordonnance validée" : "Ordonnance rejetée";
		notificationService.create(patient, null, routingKey, title,
			"Le statut de votre ordonnance a changé.", text(payload.get("prescriptionId")), payload);
	}

	private void handleStockReplenished(Map<String, Object> payload) {
		Long drugId = number(payload.get("drugId"));
		if (drugId == null) {
			return;
		}
		alertRepository.findByDrugIdAndActive(drugId, true).forEach(alert ->
			notificationService.create(alert.getPatientKeycloakId(), null,
				"stock.replenished", "Médicament de nouveau disponible",
				"Un médicament suivi est de nouveau disponible.",
				String.valueOf(drugId), payload));
	}

	private String text(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	private Long number(Object value) {
		if (value instanceof Number number) {
			return number.longValue();
		}
		try {
			return value == null ? null : Long.parseLong(String.valueOf(value));
		} catch (NumberFormatException exception) {
			return null;
		}
	}
}
