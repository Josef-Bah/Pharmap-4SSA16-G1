package tn.esprit.pharmap.stock.domain;

/** Nature d'un mouvement de stock (journal d'audit). */
public enum MovementType {
    /** Entrée de stock (réapprovisionnement, correction à la hausse). */
    IN,
    /** Sortie de stock (retrait confirmé, correction à la baisse). */
    OUT,
    /** Unités bloquées pour une réservation. */
    HOLD,
    /** Unités débloquées (réservation annulée ou expirée). */
    RELEASE
}
