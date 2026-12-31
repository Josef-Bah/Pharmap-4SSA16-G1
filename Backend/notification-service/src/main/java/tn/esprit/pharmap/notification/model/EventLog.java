package tn.esprit.pharmap.notification.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/** Every event received, with the user who caused it. Its id also makes the processing idempotent. */
@Document("events_log")
public record EventLog(@Id String id, String eventType, String author, Map<String, Object> payload,
                       int notifications, @Indexed Instant receivedAt) {
}
