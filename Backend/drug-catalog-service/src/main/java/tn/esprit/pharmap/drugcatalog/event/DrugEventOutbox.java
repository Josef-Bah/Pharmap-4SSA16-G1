package tn.esprit.pharmap.drugcatalog.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.drugcatalog.entity.OutboxEvent;
import tn.esprit.pharmap.drugcatalog.repository.OutboxEventRepository;
import tn.esprit.pharmap.drugcatalog.security.OutboxTokenCipher;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DrugEventOutbox {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final OutboxTokenCipher outboxTokenCipher;

    public void enqueue(String routingKey, PharmapEvent event) {
        try {
            OutboxEvent.OutboxEventBuilder outboxEvent = OutboxEvent.builder()
                    .id(event.eventId())
                    .routingKey(routingKey)
                    .payload(objectMapper.writeValueAsString(event))
                    .occurredAt(event.occurredAt() == null ? Instant.now() : event.occurredAt())
                    .attemptCount(0);
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwtAuthentication
                    && authentication.isAuthenticated()) {
                outboxEvent.encryptedAuthorizationToken(outboxTokenCipher.encrypt(
                        jwtAuthentication.getToken().getTokenValue(), event.eventId()));
                outboxEvent.authorizationTokenExpiresAt(jwtAuthentication.getToken().getExpiresAt());
            }
            outboxEventRepository.save(outboxEvent.build());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Pharmap event " + routingKey, exception);
        }
    }

    public PharmapEvent newEvent(
            String eventType,
            Long drugId,
            String brandName,
            String dci,
            java.math.BigDecimal previousPrice,
            java.math.BigDecimal price,
            Long equivalentDrugId,
            String equivalentBrandName) {
        return new PharmapEvent(
                UUID.randomUUID().toString(),
                eventType,
                drugId,
                brandName,
                dci,
                previousPrice,
                price,
                equivalentDrugId,
                equivalentBrandName,
                Instant.now());
    }
}
