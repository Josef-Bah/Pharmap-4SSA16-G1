package tn.esprit.pharmap.reservation;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.pharmap.reservation.domain.ReservationRepository;
import tn.esprit.pharmap.reservation.domain.ReservationStatus;
import tn.esprit.pharmap.reservation.domain.ReservationStockHoldRepository;
import tn.esprit.pharmap.reservation.domain.StockHoldStatus;
import tn.esprit.pharmap.reservation.service.ReservationService;
import tn.esprit.pharmap.reservation.web.ReservationRequest;

@SpringBootTest
@ActiveProfiles("standalone")
class ReservationServiceApplicationTests {

	@Autowired
	private ReservationService reservationService;

	@Autowired
	private ReservationRepository reservationRepository;

	@Autowired
	private ReservationStockHoldRepository stockHoldRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void createsAndCancelsReservationWithoutExternalServices() {
		var created = reservationService.create(
			"patient-test-001",
			new ReservationRequest(100L, 200L, 1, null));

		Assertions.assertNotNull(created.getId());
		Assertions.assertEquals(ReservationStatus.PENDING, created.getStatus());

		var cancelled = reservationService.cancel(created.getId());

		Assertions.assertEquals(ReservationStatus.CANCELLED, cancelled.getStatus());
		Assertions.assertEquals(
			StockHoldStatus.RELEASED,
			stockHoldRepository.findByReservationId(created.getId()).orElseThrow().getStatus());
		Assertions.assertTrue(reservationRepository.findById(created.getId()).isPresent());
	}

}
