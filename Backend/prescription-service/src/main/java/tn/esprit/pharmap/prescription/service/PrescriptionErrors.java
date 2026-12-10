package tn.esprit.pharmap.prescription.service;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Erreurs métier du service, chacune associée à un statut HTTP. */
public final class PrescriptionErrors {

    private PrescriptionErrors() {
    }

    public abstract static class PrescriptionException extends RuntimeException {
        private final HttpStatus status;

        protected PrescriptionException(HttpStatus status, String message, Throwable cause) {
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

    /** 404 : ordonnance inconnue. */
    public static class PrescriptionNotFound extends PrescriptionException {
        public PrescriptionNotFound(long id) {
            super(HttpStatus.NOT_FOUND, "Ordonnance " + id + " introuvable", null);
        }
    }

    /** 404 : la pharmacie ou le médicament n'existe pas dans son service propriétaire. */
    public static class ReferenceNotFound extends PrescriptionException {
        public ReferenceNotFound(String what, long id) {
            super(HttpStatus.NOT_FOUND, what + " " + id + " introuvable", null);
        }
    }

    /** 400 : données incohérentes (dates, quantités, médicament en double...). */
    public static class InvalidPrescription extends PrescriptionException {
        public InvalidPrescription(String message) {
            super(HttpStatus.BAD_REQUEST, message, null);
        }
    }

    /** 403 : l'ordonnance n'appartient pas au patient qui la demande. */
    public static class AccessDenied extends PrescriptionException {
        public AccessDenied(String message) {
            super(HttpStatus.FORBIDDEN, message, null);
        }
    }

    /** 409 : transition interdite dans l'état actuel (ex. valider une ordonnance déjà rejetée). */
    public static class InvalidTransition extends PrescriptionException {
        private final String currentStatus;

        public InvalidTransition(String message, String currentStatus) {
            super(HttpStatus.CONFLICT, message, null);
            this.currentStatus = currentStatus;
        }

        @Override
        public Map<String, Object> details() {
            return Map.of("currentStatus", currentStatus);
        }
    }

    /** 409 : un médicament prescrit est retiré du marché. */
    public static class WithdrawnDrug extends PrescriptionException {
        private final long drugId;

        public WithdrawnDrug(long drugId, String name) {
            super(HttpStatus.CONFLICT, "Le médicament " + name + " (" + drugId
                    + ") est retiré du marché : consultez GET /api/prescriptions/{id}/generics ou votre médecin", null);
            this.drugId = drugId;
        }

        @Override
        public Map<String, Object> details() {
            return Map.of("drugId", drugId);
        }
    }

    /** 503 : un service dont on dépend est indisponible (circuit breaker ouvert ou délai dépassé). */
    public static class DependencyUnavailable extends PrescriptionException {
        public DependencyUnavailable(String service, Throwable cause) {
            super(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service " + service + " indisponible, réessayez dans quelques instants", cause);
        }
    }
}
