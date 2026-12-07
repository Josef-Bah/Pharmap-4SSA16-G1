package tn.esprit.pharmap.candidature.service;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Erreurs métier du service, chacune associée à un statut HTTP. */
public final class CandidatErrors {

    private CandidatErrors() {
    }

    public abstract static class CandidatureException extends RuntimeException {
        private final HttpStatus status;

        protected CandidatureException(HttpStatus status, String message, Throwable cause) {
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

    /** 404 : aucune candidature pour cet identifiant. */
    public static class CandidatureNotFound extends CandidatureException {
        public CandidatureNotFound(long applicationId) {
            super(HttpStatus.NOT_FOUND, "Candidature " + applicationId + " introuvable", null);
        }
    }

    /** 404 : le candidat n'existe pas dans le service candidat. */
    public static class CandidatNotFound extends CandidatureException {
        public CandidatNotFound(long candidatId) {
            super(HttpStatus.NOT_FOUND, "Candidat " + candidatId + " introuvable", null);
        }
    }

    /** 404 : l'offre d'emploi n'existe pas dans le service job. */
    public static class JobNotFound extends CandidatureException {
        public JobNotFound(long jobId) {
            super(HttpStatus.NOT_FOUND, "Offre d'emploi " + jobId + " introuvable", null);
        }
    }

    /** 409 : l'offre existe mais n'accepte plus de candidatures. */
    public static class JobUnavailable extends CandidatureException {
        public JobUnavailable(long jobId) {
            super(HttpStatus.CONFLICT, "L'offre d'emploi " + jobId + " n'est pas disponible", null);
        }
    }

    /** 400 : la date de candidature est postérieure à la date du jour. */
    public static class FutureApplicationDate extends CandidatureException {
        public FutureApplicationDate() {
            super(HttpStatus.BAD_REQUEST, "La date de candidature ne peut pas être dans le futur", null);
        }
    }

    /** 502 : un service distant a renvoyé un document illisible ou incompatible. */
    public static class InvalidRemoteResponse extends CandidatureException {
        public InvalidRemoteResponse(String service, Throwable cause) {
            super(HttpStatus.BAD_GATEWAY, "Réponse invalide du service " + service, cause);
        }
    }

    /** 409 : une candidature existe déjà pour ce (candidat, offre). */
    public static class DuplicateApplication extends CandidatureException {
        private final long candidatId;
        private final long jobId;

        public DuplicateApplication(long candidatId, long jobId) {
            super(HttpStatus.CONFLICT,
                    "Une candidature existe déjà pour le candidat " + candidatId + " sur l'offre " + jobId, null);
            this.candidatId = candidatId;
            this.jobId = jobId;
        }

        public long candidatId() {
            return candidatId;
        }

        public long jobId() {
            return jobId;
        }

        @Override
        public Map<String, Object> details() {
            return Map.of("candidatId", candidatId, "jobId", jobId);
        }
    }

    /** 409 : la candidature a déjà été traitée (acceptée ou refusée). */
    public static class AlreadyProcessed extends CandidatureException {
        public AlreadyProcessed(long applicationId, String status) {
            super(HttpStatus.CONFLICT,
                    "La candidature " + applicationId + " a déjà été traitée (statut : " + status + ")", null);
        }
    }

    /** 400 : la décision demandée est invalide. */
    public static class InvalidDecision extends CandidatureException {
        public InvalidDecision(String message) {
            super(HttpStatus.BAD_REQUEST, message, null);
        }
    }

    /** 503 : un service dont on dépend est indisponible (circuit breaker). */
    public static class DependencyUnavailable extends CandidatureException {
        public DependencyUnavailable(String service, Throwable cause) {
            super(HttpStatus.SERVICE_UNAVAILABLE,
                    "Service " + service + " indisponible, réessayez dans quelques instants", cause);
        }
    }
}
