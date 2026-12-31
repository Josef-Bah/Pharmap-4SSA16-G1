package tn.esprit.pharmap.notification.event;

import java.math.BigDecimal;
import java.time.Instant;

public record PharmapEvent(
        String eventId,
        String eventType,
        Long drugId,
        String brandName,
        String dci,
        BigDecimal previousPrice,
        BigDecimal price,
        Long equivalentDrugId,
        String equivalentBrandName,
        Instant occurredAt
) {
}
