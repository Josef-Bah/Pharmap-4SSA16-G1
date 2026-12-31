package tn.esprit.pharmap.prescription.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.domain.PrescriptionStatus;
import tn.esprit.pharmap.prescription.domain.ReservationAllocation;
import tn.esprit.pharmap.prescription.integration.ReferenceChecker;
import tn.esprit.pharmap.prescription.integration.RemoteDtos;
import tn.esprit.pharmap.prescription.messaging.PrescriptionEvents;
import tn.esprit.pharmap.prescription.repository.PrescriptionRepository;
import tn.esprit.pharmap.prescription.repository.ReservationAllocationRepository;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.AccessDenied;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.InvalidPrescription;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.InvalidTransition;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.PrescriptionNotFound;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.WithdrawnDrug;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Cycle de vie des ordonnances : dépôt (vérifié auprès de pharmacy-service et drug-catalog-service),
 * décision du pharmacien, imputation des réservations, expiration.
 * Chaque changement d'état publie un événement {@code prescription.*} après le commit.
 */
@Service
public class PrescriptionService {

    private static final Logger log = LoggerFactory.getLogger(PrescriptionService.class);

    /** Une ordonnance en Tunisie est valable au plus 3 mois après sa date d'émission. */
    static final int MAX_VALIDITY_MONTHS = 3;

    private final PrescriptionRepository prescriptions;
    private final ReservationAllocationRepository allocations;
    private final ReferenceChecker references;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PrescriptionService(PrescriptionRepository prescriptions,
                               ReservationAllocationRepository allocations,
                               ReferenceChecker references,
                               ApplicationEventPublisher events,
                               Clock clock) {
        this.prescriptions = prescriptions;
        this.allocations = allocations;
        this.references = references;
        this.events = events;
        this.clock = clock;
    }

    public record LineCommand(long drugId, int quantity, String posology) {
    }

    public record DepositCommand(String patientKeycloakId, long pharmacyId, String doctorName,
                                 LocalDate issueDate, LocalDate expiryDate, List<LineCommand> lines) {
    }

    // ------------------------------------------------------------------ dépôt

    /**
     * Dépôt d'une ordonnance par le patient (synchrone, 2 microservices) :
     * la pharmacie destinataire est vérifiée auprès de pharmacy-service et chaque médicament auprès de
     * drug-catalog-service (existe, n'est pas retiré du marché). Le nom du médicament est conservé sur la ligne.
     * Si un des deux services est indisponible, le dépôt est refusé (503) : on n'enregistre rien de non vérifié.
     */
    @Transactional
    public Prescription deposit(DepositCommand cmd) {
        LocalDate today = LocalDate.now(clock);
        validateDates(cmd.issueDate(), cmd.expiryDate(), today);
        validateLines(cmd.lines());

        references.requirePharmacy(cmd.pharmacyId());

        Prescription prescription = new Prescription(cmd.patientKeycloakId(), cmd.pharmacyId(), cmd.doctorName().trim(),
                cmd.issueDate(), cmd.expiryDate(), Instant.now(clock));
        for (LineCommand line : cmd.lines()) {
            RemoteDtos.Drug drug = references.requireDrug(line.drugId());
            if (drug.isWithdrawn()) {
                throw new WithdrawnDrug(line.drugId(), drug.brandName());
            }
            prescription.addLine(new PrescriptionLine(line.drugId(), drug.label(), line.quantity(), line.posology()));
        }
        Prescription saved = prescriptions.save(prescription);
        events.publishEvent(PrescriptionEvents.of(PrescriptionEvents.SUBMITTED, saved, Instant.now(clock)));
        log.info("Ordonnance {} déposée par {} pour la pharmacie {} ({} ligne(s))",
                saved.getId(), saved.getPatientKeycloakId(), saved.getPharmacyId(), saved.getLines().size());
        return saved;
    }

    private static void validateDates(LocalDate issueDate, LocalDate expiryDate, LocalDate today) {
        if (issueDate.isAfter(today)) {
            throw new InvalidPrescription("La date d'émission ne peut pas être dans le futur");
        }
        if (expiryDate.isBefore(issueDate)) {
            throw new InvalidPrescription("La date d'expiration doit suivre la date d'émission");
        }
        if (expiryDate.isAfter(issueDate.plusMonths(MAX_VALIDITY_MONTHS))) {
            throw new InvalidPrescription("Une ordonnance est valable au plus " + MAX_VALIDITY_MONTHS + " mois");
        }
        if (expiryDate.isBefore(today)) {
            throw new InvalidPrescription("Cette ordonnance a déjà expiré le " + expiryDate);
        }
    }

    private static void validateLines(List<LineCommand> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new InvalidPrescription("Une ordonnance doit contenir au moins un médicament");
        }
        Set<Long> seen = new HashSet<>();
        for (LineCommand line : lines) {
            if (!seen.add(line.drugId())) {
                throw new InvalidPrescription("Le médicament " + line.drugId() + " apparaît deux fois : regroupez les quantités");
            }
        }
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public Prescription get(long id) {
        return prescriptions.findWithLines(id).orElseThrow(() -> new PrescriptionNotFound(id));
    }

    /** Détail visible par son patient (403 sinon) ; sans identifiant patient, accès pharmacien. */
    @Transactional(readOnly = true)
    public Prescription getFor(long id, String patientKeycloakId) {
        Prescription p = get(id);
        if (patientKeycloakId != null && !patientKeycloakId.equals(p.getPatientKeycloakId())) {
            throw new AccessDenied("Cette ordonnance n'appartient pas au patient " + patientKeycloakId);
        }
        return p;
    }

    @Transactional(readOnly = true)
    public List<Prescription> mine(String patientKeycloakId) {
        return prescriptions.findByPatient(patientKeycloakId);
    }

    @Transactional(readOnly = true)
    public List<Prescription> received(long pharmacyId, PrescriptionStatus status) {
        return prescriptions.findByPharmacy(pharmacyId, status);
    }

    // ------------------------------------------------------------------ décision du pharmacien

    /** Validation (aucun appel distant : reste possible même si les autres services sont en panne). */
    @Transactional
    public Prescription validate(long id) {
        Prescription p = get(id);
        requirePending(p, "valider");
        if (p.isExpiredOn(LocalDate.now(clock))) {
            // la tâche planifiée la passera à EXPIRED et publiera prescription.expired
            throw new InvalidTransition("Ordonnance expirée le " + p.getExpiryDate() + " : elle ne peut plus être validée",
                    p.getStatus().name());
        }
        p.markValidated(Instant.now(clock));
        events.publishEvent(PrescriptionEvents.of(PrescriptionEvents.VALIDATED, p, Instant.now(clock)));
        return p;
    }

    @Transactional
    public Prescription reject(long id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidPrescription("Le motif du rejet est obligatoire");
        }
        Prescription p = get(id);
        requirePending(p, "rejeter");
        p.markRejected(reason.trim(), Instant.now(clock));
        events.publishEvent(PrescriptionEvents.of(PrescriptionEvents.REJECTED, p, Instant.now(clock)));
        return p;
    }

    /** Le patient retire une ordonnance tant qu'aucune réservation ne l'utilise. */
    @Transactional
    public void withdraw(long id, String patientKeycloakId) {
        Prescription p = getFor(id, patientKeycloakId);
        if (p.getStatus() == PrescriptionStatus.USED
                || p.getLines().stream().anyMatch(l -> l.getReservedQuantity() > 0)) {
            throw new InvalidTransition("L'ordonnance " + id + " couvre déjà des réservations : elle ne peut pas être supprimée",
                    p.getStatus().name());
        }
        prescriptions.delete(p);
    }

    private static void requirePending(Prescription p, String action) {
        if (p.getStatus() != PrescriptionStatus.PENDING) {
            throw new InvalidTransition("Impossible de " + action + " l'ordonnance " + p.getId()
                    + " : elle est " + p.getStatus() + " (seule une ordonnance PENDING peut l'être)", p.getStatus().name());
        }
    }

    // ------------------------------------------------------------------ couverture (appelé par reservation-service)

    /**
     * Une ordonnance couvre un médicament si elle est validée, non expirée, et qu'il reste une quantité
     * non encore réservée pour ce médicament.
     */
    @Transactional(readOnly = true)
    public Coverage coverage(long id, long drugId) {
        Prescription p = get(id);
        Optional<PrescriptionLine> line = p.lineFor(drugId);
        boolean expired = p.isExpiredOn(LocalDate.now(clock));
        int remaining = line.map(PrescriptionLine::remaining).orElse(0);
        String reason;
        if (line.isEmpty()) {
            reason = "Médicament non prescrit";
        } else if (p.getStatus() != PrescriptionStatus.VALIDATED) {
            reason = "Ordonnance " + p.getStatus();
        } else if (expired) {
            reason = "Ordonnance expirée le " + p.getExpiryDate();
        } else if (remaining == 0) {
            reason = "Quantité prescrite déjà entièrement réservée";
        } else {
            reason = null;
        }
        return new Coverage(p.getId(), drugId, reason == null, remaining, reason);
    }

    public record Coverage(long prescriptionId, long drugId, boolean covered, int remainingQuantity, String reason) {
    }

    // ------------------------------------------------------------------ événements reservation.* (asynchrone)

    /**
     * {@code reservation.accepted} : la quantité réservée est imputée sur l'ordonnance validée du patient
     * (pharmacie et médicament identiques, la plus proche de l'expiration d'abord). Quand toutes les lignes
     * sont couvertes, l'ordonnance passe à USED et {@code prescription.used} est publié.
     * Idempotent : une réservation déjà imputée est ignorée.
     */
    @Transactional
    public Optional<Prescription> onReservationAccepted(long reservationId, String patientKeycloakId,
                                                        long pharmacyId, long drugId, int quantity) {
        if (allocations.existsByReservationId(reservationId)) {
            log.info("Réservation {} déjà imputée : événement ignoré", reservationId);
            return Optional.empty();
        }
        LocalDate today = LocalDate.now(clock);
        for (Prescription p : prescriptions.findCandidatesForReservation(patientKeycloakId, pharmacyId, drugId,
                PrescriptionStatus.VALIDATED)) {
            if (p.isExpiredOn(today)) {
                continue;
            }
            PrescriptionLine line = p.lineFor(drugId).orElseThrow();
            int granted = line.reserve(quantity);
            if (granted == 0) {
                continue;
            }
            allocations.save(new ReservationAllocation(reservationId, p.getId(), drugId, granted, Instant.now(clock)));
            if (p.isFullyReserved()) {
                p.markUsed();
                events.publishEvent(PrescriptionEvents.of(PrescriptionEvents.USED, p, Instant.now(clock)));
            }
            log.info("Réservation {} : {} unité(s) du médicament {} imputée(s) sur l'ordonnance {}",
                    reservationId, granted, drugId, p.getId());
            return Optional.of(p);
        }
        log.info("Réservation {} : aucune ordonnance validée à imputer (médicament {} sans ordonnance ?)", reservationId, drugId);
        return Optional.empty();
    }

    /**
     * {@code reservation.cancelled} / {@code reservation.expired} : les unités sont rendues à l'ordonnance,
     * qui redevient VALIDATED si elle était USED (et qu'elle n'a pas expiré entre-temps).
     */
    @Transactional
    public Optional<Prescription> onReservationReleased(long reservationId) {
        Optional<ReservationAllocation> found = allocations.findByReservationId(reservationId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ReservationAllocation allocation = found.get();
        Optional<Prescription> maybe = prescriptions.findWithLines(allocation.getPrescriptionId());
        allocations.delete(allocation);
        if (maybe.isEmpty()) {
            return Optional.empty();
        }
        Prescription p = maybe.get();
        p.lineFor(allocation.getDrugId()).ifPresent(l -> l.release(allocation.getQuantity()));
        if (p.getStatus() == PrescriptionStatus.USED && !p.isExpiredOn(LocalDate.now(clock))) {
            p.reopenAfterRelease();
        }
        log.info("Réservation {} libérée : {} unité(s) rendue(s) à l'ordonnance {}",
                reservationId, allocation.getQuantity(), p.getId());
        return Optional.of(p);
    }

    // ------------------------------------------------------------------ expiration planifiée

    /** Passe à EXPIRED les ordonnances en attente ou validées dont la date est dépassée (publie prescription.expired). */
    @Transactional
    public int expireOverdue() {
        Instant now = Instant.now(clock);
        List<Prescription> overdue = prescriptions.findOverdue(
                List.of(PrescriptionStatus.PENDING, PrescriptionStatus.VALIDATED), LocalDate.now(clock));
        for (Prescription p : overdue) {
            p.markExpired();
            events.publishEvent(PrescriptionEvents.of(PrescriptionEvents.EXPIRED, p, now));
        }
        if (!overdue.isEmpty()) {
            log.info("{} ordonnance(s) expirée(s)", overdue.size());
        }
        return overdue.size();
    }

    /** Indicateurs pour l'endpoint Actuator. */
    @Transactional(readOnly = true)
    public Map<String, Long> countsByStatus() {
        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (PrescriptionStatus s : PrescriptionStatus.values()) {
            counts.put(s.name(), prescriptions.countByStatus(s));
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public long pendingOlderThan(Instant limit) {
        return prescriptions.countByStatusAndCreatedAtBefore(PrescriptionStatus.PENDING, limit);
    }
}
