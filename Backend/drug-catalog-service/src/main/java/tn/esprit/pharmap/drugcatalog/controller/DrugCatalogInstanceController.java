package tn.esprit.pharmap.drugcatalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/drugs/instance")
@Tag(name = "Drug Catalog", description = "Catalog instance diagnostics")
public class DrugCatalogInstanceController {

    @Value("${server.port}")
    private String port;

    @Value("${HOSTNAME:local}")
    private String instance;

    @GetMapping
    @Operation(summary = "Return the serving catalog instance for load-balancing checks")
    public Map<String, String> instance() {
        return Map.of("service", "drug-catalog-service", "status", "UP", "port", port, "instance", instance);
    }
}
