package tn.esprit.pharmap.notification.event;

import java.util.Map;

/**
 * An event from any service: its routing key and its JSON fields.
 *
 * @param authorization header to reuse for synchronous calls, null when the event carried no valid token
 */
public record IncomingEvent(String id, String type, Map<String, Object> payload, String author, String authorization) {

    public String text(String field) {
        Object value = payload.get(field);
        return value == null ? null : value.toString();
    }

    public Long number(String field) {
        return payload.get(field) instanceof Number number ? number.longValue() : null;
    }
}
