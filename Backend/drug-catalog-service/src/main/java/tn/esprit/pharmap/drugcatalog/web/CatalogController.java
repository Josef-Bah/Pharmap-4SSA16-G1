package tn.esprit.pharmap.drugcatalog.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CatalogController {

	@GetMapping({"/api/drugs", "/api/categories"})
	public List<Object> list() {
		return List.of();
	}
}
