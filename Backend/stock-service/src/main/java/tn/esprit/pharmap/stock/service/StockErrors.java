package tn.esprit.pharmap.stock.service;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Erreurs métier du service, chacune associée à un statut HTTP. */
public final class StockErrors {

    private StockErrors() {
    }

    public abstract static class StockException extends RuntimeException {
        private final HttpStatus status;

        protected StockException(HttpStatus status, String message, Throwable cause) {
            super(message, cause);
            this.status = status;
        }

        public HttpStatus status() {
            return status;
        }

        /** Informations complémentaires exposées dans la réponse d'erreur. */
        public Map<String, Object> details() {
            return Map.of();
        }
    }

    /** 404 : aucun article en stock pour cette pharmacie et ce médicament. */
    public static class StockNotFound extends StockException {
        public StockNotFound(long pharmacyId, long drugId) {
            super(HttpStatus.NOT_FOUND,
                    "Aucun stock pour le médicament " + drugId + " dans la pharmacie " + pharmacyId, null);
        }

        public StockNotFound(long stockItemId) {
            super(HttpStatus.NOT_FOUND, "Article en stock " + stockItemId + " introuvable", null);
        }
    }

    /** 404 : aucun blocage connu pour cette réservation. */
    public static class HoldNotFound extends StockException {
        public HoldNotFound(long reservationId) {
            super(HttpStatus.NOT_FOUND, "Aucun blocage de stock pour la réservation " + reservationId, null);
        }
    }

    /** 404 : la pharmacie ou le médicament n'existe pas dans le service propriétaire. */
    public static class ReferenceNotFound extends StockException {
        public ReferenceNotFound(String what, long id) {
            super(HttpStatus.NOT_FOUND, what + " " + id + " introuvable", null);
        }
    }

    /** 409 : pas assez d'unités disponibles. */
    public static class InsufficientStock extends StockException {
        private final int requested;
        private final int available;

        public InsufficientStock(int requested, int available) {
            super(HttpStatus.CONFLICT,
                    "Stock insuffisant : " + requested + " demandé(s), " + available + " disponible(s)", null);
            this.requested = requested;
            this.available = available;
        }

        public int requested() {
            return requested;
        }

        public int available() {
            return available;
        }

        @Override
        public Map<String, Object> details() {
            return Map.of("requested", requested, "available", available);
        }
    }

    /** 409 : l'opération n'est pas permise dans l'état actuel. */
    public static class InvalidOperation extends StockException {
        public InvalidOperation(String message) {
            super(HttpStatus.CONFLICT, message, null);
        }
    }

    /** 409 : trop de modifications concurrentes, le client peut réessayer. */
    public static class Conflict extends StockException {
        public Conflict(String message, Throwable cause) {
            super(HttpStatus.CONFLICT, message, cause);
        }
    }

    /** 503 : un service dont on dépend est indisponible (circuit breaker). */
    public static class DependencyUnavailable extends StockException {
        public DependencyUnavailable(String service, Throwable cause) {
            super(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service " + service + " indisponible, réessayez dans quelques instants", cause);
        }
    }
}
