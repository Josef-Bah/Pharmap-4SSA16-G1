package tn.esprit.pharmap.notification.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * A message for one {@link Recipient}. {@code payload} is the original event: its fields depend on the type,
 * which is why this service uses a document database.
 */
@Document("notifications")
@CompoundIndex(name = "inbox", def = "{'recipient': 1, 'createdAt': -1}")
public record Notification(@Id String id, String recipient, String type, String title, String message,
                           Map<String, Object> payload, boolean read, Instant createdAt) {

    public Notification markRead() {
        return new Notification(id, recipient, type, title, message, payload, true, createdAt);
    }
}
