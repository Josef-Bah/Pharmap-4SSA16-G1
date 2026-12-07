package tn.esprit.pharmap.candidature.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.pharmap.candidature.config.CandidatureProperties;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;
import tn.esprit.pharmap.candidature.integration.ReferenceChecker;
import tn.esprit.pharmap.candidature.repository.ApplicationRepository;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationResponse;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationUpdateRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.DecisionRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Règles métier des candidatures (atelier 3).
 * <ul>
 *   <li>Règle 1 : une candidature ne peut être déposée que si le candidat et l'offre existent
 *       vraiment (appels OpenFeign via le circuit breaker) ; 404 sinon.</li>
 *   <li>Règle 2 : un candidat ne peut pas postuler deux fois sur la même offre ;
 *       {@code UNIQUE(candidateId, jobId)} → 409 en cas de doublon.</li>
 *   <li>Règle 3 : seule une candidature en attente peut être traitée ; déjà acceptée ou refusée → 409.</li>
 *   <li>Règle 4 : la décision (accepter/refuser) doit être une valeur valide de l'énumération ;
 *       sinon 400 (validation Jakarta).</li>
 *   <li>Règle 5 : seule une candidature en attente peut être supprimée ; sinon 409.</li>
 * </ul>
 */
@Service
public class CandidatureService {

    private static final Logger log = LoggerFactory.getLogger(CandidatureService.class);

    private final ApplicationRepository applications;
    private final ReferenceChecker references;
    private final CandidatureProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    public CandidatureService(ApplicationRepository applications,
                              ReferenceChecker references,
                              CandidatureProperties props,
                              Clock clock,
                              PlatformTransactionManager transactionManager) {
        this.applications = applications;
        this.references = references;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ lectures

    public Application findById(long applicationId) {
        return applications.findById(applicationId)
                .orElseThrow(() -> new CandidatErrors.CandidatureNotFound(applicationId));
    }

    public java.util.List<Application> findByCandidateId(long candidateId) {
        return applications.findByCandidateIdOrderByAppliedAtDesc(candidateId);
    }

    public java.util.List<Application> findByJobId(long jobId) {
        return applications.findByJobIdOrderByAppliedAtDesc(jobId);
    }

    public java.util.List<Application> findByStatus(ApplicationStatus status) {
        return applications.findByStatusOrderByAppliedAtDesc(status);
    }

    public List<Application> findByFilters(Long candidateId, Long jobId, ApplicationStatus status) {
        return applications.findByFilters(candidateId, jobId, status);
    }

    public ApplicationResponse findDetailedById(long applicationId) {
        Application application = findById(applicationId);
        return ApplicationResponse.from(application,
                references.getCandidat(application.getCandidateId()),
                references.getJob(application.getJobId()));
    }

    // ------------------------------------------------------------------ écritures

    /** Dépose une candidature. Vérifie candidat et offre avant d'écrire (Règle 1 et 2). */
    public Application apply(ApplicationRequest request) {
        Instant now = Instant.now(clock);
        LocalDate applicationDate = request.applicationDate() == null
                ? LocalDate.now(clock)
                : request.applicationDate();
        if (applicationDate.isAfter(LocalDate.now(clock))) {
            throw new CandidatErrors.FutureApplicationDate();
        }
        references.assertCandidatExists(request.candidateId());
        references.assertJobAvailable(request.jobId());
        try {
            return tx.execute(status -> {
                if (applications.findByCandidateIdAndJobId(request.candidateId(), request.jobId()).isPresent()) {
                    throw new CandidatErrors.DuplicateApplication(request.candidateId(), request.jobId());
                }
                return applications.saveAndFlush(new Application(request.candidateId(), request.jobId(),
                        request.motivation(), applicationDate, now));
            });
        } catch (DataIntegrityViolationException exception) {
            if (applications.findByCandidateIdAndJobId(request.candidateId(), request.jobId()).isPresent()) {
                throw new CandidatErrors.DuplicateApplication(request.candidateId(), request.jobId());
            }
            throw exception;
        }
    }

    public Application update(long applicationId, ApplicationUpdateRequest request) {
        LocalDate applicationDate = request.applicationDate();
        if (applicationDate != null && applicationDate.isAfter(LocalDate.now(clock))) {
            throw new CandidatErrors.FutureApplicationDate();
        }
        return tx.execute(status -> {
            Application application = applications.findById(applicationId)
                    .orElseThrow(() -> new CandidatErrors.CandidatureNotFound(applicationId));
            application.setMotivation(request.motivation());
            if (applicationDate != null) {
                application.setApplicationDate(applicationDate);
            }
            return applications.saveAndFlush(application);
        });
    }

    /** Accepte ou refuse une candidature en attente (Règle 3 et 4). */
    public Application decide(long applicationId, DecisionRequest request) {
        ApplicationStatus decision = request.decision();
        if (decision == null || decision == ApplicationStatus.PENDING) {
            throw new CandidatErrors.InvalidDecision("La décision doit être ACCEPTED ou REJECTED");
        }
        Instant now = Instant.now(clock);
        return tx.execute(status -> {
            Application a = applications.findById(applicationId)
                    .orElseThrow(() -> new CandidatErrors.CandidatureNotFound(applicationId));
            if (a.getStatus() != ApplicationStatus.PENDING) {
                throw new CandidatErrors.AlreadyProcessed(applicationId, a.getStatus().name());
            }
            a.setStatus(decision);
            a.setDecidedAt(now);
            return applications.saveAndFlush(a);
        });
    }

    /** Supprime une candidature uniquement si elle est encore en attente (Règle 5). */
    public void delete(long applicationId) {
        Instant now = Instant.now(clock);
        tx.execute(status -> {
            Application a = applications.findById(applicationId)
                    .orElseThrow(() -> new CandidatErrors.CandidatureNotFound(applicationId));
            if (a.getStatus() != ApplicationStatus.PENDING) {
                throw new CandidatErrors.AlreadyProcessed(applicationId, a.getStatus().name());
            }
            applications.delete(a);
            log.info("Candidature {} supprimée (était {})", applicationId, a.getStatus());
            return null;
        });
    }
}
