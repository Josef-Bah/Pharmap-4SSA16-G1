package tn.esprit.pharmap.candidature.integration;

import feign.FeignException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.candidature.service.CandidatErrors;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.Candidate;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.JobDto;

import java.util.function.Supplier;

/**
 * Vérifie, avant d'enregistrer une candidature, que le candidat et l'offre d'emploi existent
 * réellement dans leurs services propriétaires (appels synchrones OpenFeign).
 * <p>
 * Chaque appel passe par un circuit breaker : si le service appelé est en panne, on répond
 * 503 plutôt que d'enregistrer une candidature non vérifiée. Un 404 du service appelé n'est PAS
 * une panne : il est traduit en « référence introuvable » sans ouvrir le circuit.
 */
@Component
public class ReferenceChecker {

    private static final Logger log = LoggerFactory.getLogger(ReferenceChecker.class);

    private final CandidatClient candidats;
    private final JobClient jobs;
    private final CircuitBreakerFactory<?, ?> breakers;
    private final boolean enabled;

    public ReferenceChecker(CandidatClient candidats,
                            JobClient jobs,
                            CircuitBreakerFactory<?, ?> breakers,
                            @Value("${pharmap.integration.validate-references:false}") boolean enabled) {
        this.candidats = candidats;
        this.jobs = jobs;
        this.breakers = breakers;
        this.enabled = enabled;
        log.info("Validation des références via OpenFeign : {}", enabled ? "ACTIVÉE" : "désactivée");
    }

    public Candidate getCandidat(long candidatId) {
        if (!enabled) {
            return null;
        }
        Candidate candidate = call("CANDIDAT", () -> candidats.getCandidat(candidatId),
                () -> new CandidatErrors.CandidatNotFound(candidatId));
        if (candidate == null || candidate.id() == null) {
            throw new CandidatErrors.InvalidRemoteResponse("CANDIDAT", null);
        }
        return candidate;
    }

    public JobDto getJob(long jobId) {
        if (!enabled) {
            return null;
        }
        JobDto job = call("JOB", () -> jobs.getJob(jobId), () -> new CandidatErrors.JobNotFound(jobId));
        if (job == null || job.id() == null || job.available() == null) {
            throw new CandidatErrors.InvalidRemoteResponse("JOB", null);
        }
        return job;
    }

    public void assertCandidatExists(long candidatId) {
        getCandidat(candidatId);
    }

    public void assertJobAvailable(long jobId) {
        if (!enabled) {
            return;
        }
        if (!getJob(jobId).available()) {
            throw new CandidatErrors.JobUnavailable(jobId);
        }
    }

    private <T> T call(String service, Supplier<T> call,
                       Supplier<CandidatErrors.CandidatureException> notFound) {
        return breakers.create(service).run(
                () -> {
                    try {
                        return call.get();
                    } catch (FeignException.NotFound notFoundResponse) {
                        throw notFound.get();
                    } catch (DecodeException decodeFailure) {
                        throw new CandidatErrors.InvalidRemoteResponse(service, decodeFailure);
                    } catch (CandidatErrors.CandidatureException domainFailure) {
                        throw domainFailure;
                    }
                },
                failure -> {
                    CandidatErrors.CandidatureException domainFailure = findDomainFailure(failure);
                    if (domainFailure != null) {
                        throw domainFailure;
                    }
                    DecodeException decodeFailure = findDecodeFailure(failure);
                    if (decodeFailure != null) {
                        throw new CandidatErrors.InvalidRemoteResponse(service, decodeFailure);
                    }
                    log.warn("Appel à {} impossible : {}", service, failure.toString());
                    throw new CandidatErrors.DependencyUnavailable(service, failure);
                });
    }

    private CandidatErrors.CandidatureException findDomainFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof CandidatErrors.CandidatureException domainFailure) {
                return domainFailure;
            }
        }
        return null;
    }

    private DecodeException findDecodeFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof DecodeException decodeFailure) {
                return decodeFailure;
            }
        }
        return null;
    }
}
