package tn.esprit.pharmap.notification.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Alert document as specified in Pharmap Validation 1 (Slide 20).
 * Collections: alerts
 */
@Document(collection = "alerts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alert {

    @Id
    private String id;

    private String patientId;

    private Long drugId;

    private String city;

    private int radiusKm;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private Instant createdAt = Instant.now();

    public boolean matches(Long eventDrugId, String eventCity) {
        if (!this.active) return false;
        if (this.drugId != null && !this.drugId.equals(eventDrugId)) return false;
        if (this.city != null && eventCity != null && !this.city.equalsIgnoreCase(eventCity)) return false;
        return true;
    }
}
