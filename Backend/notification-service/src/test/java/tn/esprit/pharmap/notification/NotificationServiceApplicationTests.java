package tn.esprit.pharmap.notification;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import tn.esprit.pharmap.notification.domain.Notification;
import tn.esprit.pharmap.notification.domain.NotificationRepository;
import tn.esprit.pharmap.notification.service.NotificationService;

import java.util.Map;

class NotificationServiceApplicationTests {
	@Test
	void createsNotificationForPatient() {
		NotificationRepository repository = Mockito.mock(NotificationRepository.class);
		NotificationService service = new NotificationService(repository);
		Mockito.when(repository.save(Mockito.any(Notification.class)))
			.thenAnswer(invocation -> invocation.getArgument(0));

		Notification notification = service.create("patient-1", null,
			"reservation.created", "Réservation créée",
			"Votre réservation est créée.", "15", Map.of("reservationId", 15));

		Assertions.assertEquals("patient-1", notification.getRecipientKeycloakId());
		Assertions.assertEquals("reservation.created", notification.getType());
		Assertions.assertFalse(notification.isRead());
		Mockito.verify(repository).save(Mockito.any(Notification.class));
	}
}
