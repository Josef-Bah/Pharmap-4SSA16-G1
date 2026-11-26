package tn.esprit.pharmap.stock.domain;

/** Niveau de disponibilité d'un médicament dans une pharmacie. */
public enum StockLevel {
    /** Plus aucune unité disponible. */
    OUT_OF_STOCK,
    /** Disponible, mais sous le seuil d'alerte de la pharmacie. */
    LOW,
    /** Stock confortable. */
    AVAILABLE
}
