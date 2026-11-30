package tn.esprit.pharmap.drugcatalog.web;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class DrugCatalogDemoController {

	@GetMapping("/drugs")
	@Operation(summary = "Search medicines", description = "Gateway smoke-test endpoint. Returns an empty list until catalog persistence is implemented.")
	List<Map<String, Object>> searchDrugs(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category) {
		return List.of();
	}

	@GetMapping("/categories")
	@Operation(summary = "List medicine categories", description = "Gateway smoke-test endpoint. Returns an empty list until catalog persistence is implemented.")
	List<Map<String, Object>> listCategories() {
		return List.of();
	}
}
