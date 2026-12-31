package tn.esprit.pharmap.prescription.domain;

/**
 * Cycle de vie d'une ordonnance.
 * <pre>
 * PENDING --validate--> VALIDATED --(toutes les lignes réservées)--> USED
 *    |                      |  ^                                        |
 *    |                      |  +------(réservation annulée/expirée)-----+
 *    +--reject--> REJECTED  +--(date d'expiration dépassée)--> EXPIRED
 * </pre>
 */
public enum PrescriptionStatus {
    /** Déposée par le patient, en attente de la décision du pharmacien. */
    PENDING,
    /** Validée par le pharmacien : peut couvrir des réservations. */
    VALIDATED,
    /** Rejetée par le pharmacien (motif obligatoire). */
    REJECTED,
    /** Toutes les quantités prescrites ont été réservées. */
    USED,
    /** Date de validité dépassée avant d'être entièrement utilisée. */
    EXPIRED;

    /** Une ordonnance dans cet état ne peut plus évoluer. */
    public boolean isFinal() {
        return this == REJECTED || this == EXPIRED;
    }
}
