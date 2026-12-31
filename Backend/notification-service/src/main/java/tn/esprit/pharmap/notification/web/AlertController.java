package tn.esprit.pharmap.notification.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmap.notification.service.AlertService;
import tn.esprit.pharmap.notification.web.dto.AlertRequest;
import tn.esprit.pharmap.notification.web.dto.AlertResponse;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Back-in-stock subscriptions of the connected patient")
@ApiResponse(responseCode = "401", description = "No valid token")
@ApiResponse(responseCode = "403", description = "Not a PATIENT")
public class AlertController {

    private final AlertService service;

    @GetMapping("/me")
    @Operation(summary = "My alerts")
    @ApiResponse(responseCode = "200")
    public List<AlertResponse> mine(JwtAuthenticationToken caller) {
        return service.list(caller.getToken().getSubject()).stream().map(AlertResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Tell me when a drug is back in stock")
    @ApiResponse(responseCode = "201", description = "Subscribed")
    @ApiResponse(responseCode = "400", description = "Invalid request")
    @ApiResponse(responseCode = "409", description = "Already subscribed")
    public AlertResponse create(@Valid @RequestBody AlertRequest request, JwtAuthenticationToken caller) {
        return AlertResponse.from(service.create(caller.getToken().getSubject(), request.drugId(), request.city(),
                "Bearer " + caller.getToken().getTokenValue()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unsubscribe")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Unknown, or someone else's alert")
    public void delete(@PathVariable String id, JwtAuthenticationToken caller) {
        service.delete(caller.getToken().getSubject(), id);
    }
}
