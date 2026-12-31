package tn.esprit.pharmap.pharmacy.event;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Domain event published on exchange {@code pharmap.events} with routing key
 * {@code pharmacy.duty.changed} whenever a duty period is added to or removed from a pharmacy.
 * It is also the JSON payload of the message.
 */
public record DutyChangedEvent(
        Action action,
        Long pharmacyId,
        String pharmacyName,
        String city,
        LocalDate startDate,
        LocalDate endDate,
        Instant occurredAt) {

    public enum Action { ADDED, REMOVED }
}
