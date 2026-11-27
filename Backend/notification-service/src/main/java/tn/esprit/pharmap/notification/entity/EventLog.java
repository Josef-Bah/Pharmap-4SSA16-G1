package tn.esprit.pharmap.notification.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * EventLog document as specified in Pharmap Validation 1 (Slide 20).
 * Collections: events_log
 */
@Document(collection = "events_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventLog {

    @Id
    private String id;

    private String source;

    private String eventType;

    private Map<String, Object> payload;

    @Builder.Default
    private Instant receivedAt = Instant.now();
}
