package tn.esprit.pharmap.notification.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** "Tell me when this drug is back in stock", in one city or everywhere when {@code city} is null. */
@Document("alerts")
@CompoundIndex(name = "one_alert_per_patient_drug_city", def = "{'patientId': 1, 'drugId': 1, 'city': 1}", unique = true)
public record Alert(@Id String id, String patientId, Long drugId, String drugName, String city, Instant createdAt) {

    /** An unknown pharmacy city matches too: one notification too many is better than a missed one. */
    public boolean covers(String pharmacyCity) {
        return city == null || pharmacyCity == null || city.equalsIgnoreCase(pharmacyCity);
    }
}
