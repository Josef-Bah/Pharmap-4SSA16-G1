package tn.esprit.pharmap.stock.domain;

/** Cycle de vie d'un blocage de stock lié à une réservation. */
public enum HoldStatus {
    /** Unités bloquées, en attente de retrait. */
    ACTIVE,
    /** Retrait confirmé : les unités ont quitté le stock. */
    CONFIRMED,
    /** Débloqué suite à une annulation. */
    RELEASED,
    /** Débloqué automatiquement car non retiré à temps. */
    EXPIRED
}
