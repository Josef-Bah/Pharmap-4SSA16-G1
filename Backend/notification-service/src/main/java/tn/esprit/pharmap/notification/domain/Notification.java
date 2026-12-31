package tn.esprit.pharmap.notification.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

@Document(collection = "notifications")
public class Notification {
	@Id
	private String id;
	private String recipientKeycloakId;
	private String audienceRole;
	private String type;
	private String title;
	private String message;
	private String referenceId;
	private Map<String, Object> payload;
	private boolean read;
	private Instant createdAt;

	public Notification() {
	}

	public Notification(String recipientKeycloakId, String audienceRole, String type,
						String title, String message, String referenceId,
						Map<String, Object> payload) {
		this.recipientKeycloakId = recipientKeycloakId;
		this.audienceRole = audienceRole;
		this.type = type;
		this.title = title;
		this.message = message;
		this.referenceId = referenceId;
		this.payload = payload;
		this.read = false;
		this.createdAt = Instant.now();
	}

	public String getId() { return id; }
	public String getRecipientKeycloakId() { return recipientKeycloakId; }
	public String getAudienceRole() { return audienceRole; }
	public String getType() { return type; }
	public String getTitle() { return title; }
	public String getMessage() { return message; }
	public String getReferenceId() { return referenceId; }
	public Map<String, Object> getPayload() { return payload; }
	public boolean isRead() { return read; }
	public Instant getCreatedAt() { return createdAt; }
	public void markRead() { this.read = true; }
}
