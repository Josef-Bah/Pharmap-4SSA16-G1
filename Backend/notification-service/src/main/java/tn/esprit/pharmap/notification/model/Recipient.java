package tn.esprit.pharmap.notification.model;

/**
 * Address of a notification: one user, or everyone who manages a pharmacy.
 * Events only name the pharmacy, never its pharmacist.
 */
public final class Recipient {

    private Recipient() {
    }

    public static String user(String keycloakId) {
        return "user:" + keycloakId;
    }

    public static String pharmacy(Long pharmacyId) {
        return "pharmacy:" + pharmacyId;
    }
}
