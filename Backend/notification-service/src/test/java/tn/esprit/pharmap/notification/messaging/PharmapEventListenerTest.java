package tn.esprit.pharmap.notification.messaging;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import tn.esprit.pharmap.notification.domain.AlertRepository;
import tn.esprit.pharmap.notification.domain.EventLogRepository;
import tn.esprit.pharmap.notification.service.NotificationService;

import java.util.Map;

class PharmapEventListenerTest {
	@Test
	void reservationEventCreatesPatientNotificationAndEventLog() {
		NotificationService notificationService = Mockito.mock(NotificationService.class);
		AlertRepository alertRepository = Mockito.mock(AlertRepository.class);
		EventLogRepository eventLogRepository = Mockito.mock(EventLogRepository.class);
		PharmapEventListener listener = new PharmapEventListener(
			notificationService, alertRepository, eventLogRepository);

		listener.onEvent(Map.of(
			"reservationId", 15,
			"patientKeycloakId", "patient-1",
			"status", "PENDING"), "reservation.created");

		Mockito.verify(eventLogRepository).save(Mockito.any());
		Mockito.verify(notificationService).create(
			"patient-1", null, "reservation.created",
			"Réservation créée", "Votre réservation est maintenant PENDING.",
			"15", Map.of(
				"reservationId", 15,
				"patientKeycloakId", "patient-1",
				"status", "PENDING"));
	}
}
