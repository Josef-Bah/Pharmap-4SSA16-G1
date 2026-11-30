package tn.esprit.pharmap.reservation.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReservationController {

	@GetMapping("/api/reservations/me")
	public List<Object> listMine() {
		return List.of();
	}
}
