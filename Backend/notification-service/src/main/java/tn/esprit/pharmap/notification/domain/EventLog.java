package tn.esprit.pharmap.notification.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

@Document(collection = "events_log")
public class EventLog {
	@Id
	private String id;
	private String source;
	private String routingKey;
	private Map<String, Object> payload;
	private Instant receivedAt;

	public EventLog() {
	}

	public EventLog(String source, String routingKey, Map<String, Object> payload) {
		this.source = source;
		this.routingKey = routingKey;
		this.payload = payload;
		this.receivedAt = Instant.now();
	}

	public String getId() { return id; }
	public String getSource() { return source; }
	public String getRoutingKey() { return routingKey; }
	public Map<String, Object> getPayload() { return payload; }
	public Instant getReceivedAt() { return receivedAt; }
}
