package tn.esprit.pharmap.reservation.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.reservation.domain.Reservation;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ReservationEventPublisher {
	private static final Logger log = LoggerFactory.getLogger(ReservationEventPublisher.class);
	public static final String EXCHANGE = "pharmap.events";

	private final RabbitTemplate rabbitTemplate;
	private final boolean integrationsEnabled;

	public ReservationEventPublisher(
		RabbitTemplate rabbitTemplate,
		@Value("${reservation.integrations.enabled:true}") boolean integrationsEnabled) {
		this.rabbitTemplate = rabbitTemplate;
		this.integrationsEnabled = integrationsEnabled;
	}

	public void publish(String routingKey, Reservation reservation) {
		if (!integrationsEnabled) {
			return;
		}

		Map<String, Object> event = new LinkedHashMap<>();
		event.put("reservationId", reservation.getId());
		event.put("patientKeycloakId", reservation.getPatientKeycloakId());
		event.put("pharmacyId", reservation.getPharmacyId());
		event.put("drugId", reservation.getDrugId());
		event.put("quantity", reservation.getQuantity());
		event.put("status", reservation.getStatus().name());
		event.put("occurredAt", Instant.now());
		try {
			rabbitTemplate.convertAndSend(EXCHANGE, routingKey, event);
		} catch (RuntimeException exception) {
			log.error("Impossible de publier l'événement RabbitMQ {}", routingKey, exception);
		}
	}
}
