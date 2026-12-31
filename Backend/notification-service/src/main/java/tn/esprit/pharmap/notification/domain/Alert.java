package tn.esprit.pharmap.notification.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "alerts")
public class Alert {
	@Id
	private String id;
	private String patientKeycloakId;
	private Long drugId;
	private String city;
	private Double radiusKm;
	private boolean active;
	private Instant createdAt;

	public Alert() {
	}

	public Alert(String patientKeycloakId, Long drugId, String city, Double radiusKm) {
		this.patientKeycloakId = patientKeycloakId;
		this.drugId = drugId;
		this.city = city;
		this.radiusKm = radiusKm;
		this.active = true;
		this.createdAt = Instant.now();
	}

	public String getId() { return id; }
	public String getPatientKeycloakId() { return patientKeycloakId; }
	public Long getDrugId() { return drugId; }
	public String getCity() { return city; }
	public Double getRadiusKm() { return radiusKm; }
	public boolean isActive() { return active; }
	public Instant getCreatedAt() { return createdAt; }
	public void deactivate() { this.active = false; }
}
