package tn.esprit.pharmap.stock.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/stocks")
@Tag(name = "Stock", description = "Stock service endpoints")
public class StockStatusController {

    @Value("${server.port}")
    private String port;

    @GetMapping("/status")
    @Operation(summary = "Check that the stock API is reachable")
    public Map<String, String> status() {
        return Map.of("service", "stock-service", "status", "UP", "port", port);
    }
}
