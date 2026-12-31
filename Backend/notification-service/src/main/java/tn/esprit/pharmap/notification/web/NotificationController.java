package tn.esprit.pharmap.notification.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmap.notification.model.EventLog;
import tn.esprit.pharmap.notification.security.Caller;
import tn.esprit.pharmap.notification.service.NotificationService;
import tn.esprit.pharmap.notification.web.dto.NotificationResponse;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Inbox of the connected user, filled by the events of the other services")
@ApiResponse(responseCode = "401", description = "No valid token")
public class NotificationController {

    private final NotificationService service;

    @GetMapping("/me")
    @Operation(summary = "My notifications, newest first (a pharmacist also gets those of their pharmacy)")
    @ApiResponse(responseCode = "200")
    public List<NotificationResponse> mine(@RequestParam(defaultValue = "false") boolean unread,
                                           JwtAuthenticationToken caller) {
        return service.list(Caller.recipients(caller), unread).stream().map(NotificationResponse::from).toList();
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark as read")
    @ApiResponse(responseCode = "200")
    @ApiResponse(responseCode = "404", description = "Unknown, or addressed to someone else")
    public NotificationResponse markRead(@PathVariable String id, JwtAuthenticationToken caller) {
        return NotificationResponse.from(service.markRead(Caller.recipients(caller), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Unknown, or addressed to someone else")
    public void delete(@PathVariable String id, JwtAuthenticationToken caller) {
        service.delete(Caller.recipients(caller), id);
    }

    @GetMapping("/events")
    @Operation(summary = "Last 50 events received from RabbitMQ (ADMIN)")
    @ApiResponse(responseCode = "200")
    @ApiResponse(responseCode = "403", description = "Not an ADMIN")
    public List<EventLog> events() {
        return service.recentEvents();
    }
}
