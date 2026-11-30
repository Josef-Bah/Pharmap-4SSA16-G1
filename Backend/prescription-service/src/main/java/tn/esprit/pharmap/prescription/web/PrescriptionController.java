package tn.esprit.pharmap.prescription.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PrescriptionController {

	@GetMapping("/api/prescriptions/me")
	public List<Object> listMine() {
		return List.of();
	}
}
