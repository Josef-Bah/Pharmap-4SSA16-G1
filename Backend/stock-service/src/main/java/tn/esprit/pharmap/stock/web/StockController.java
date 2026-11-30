package tn.esprit.pharmap.stock.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

	@GetMapping("/api/stocks")
	public List<Object> list() {
		return List.of();
	}
}
