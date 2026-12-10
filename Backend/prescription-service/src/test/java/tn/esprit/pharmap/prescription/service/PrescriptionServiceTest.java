package tn.esprit.pharmap.prescription.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.domain.PrescriptionStatus;
import tn.esprit.pharmap.prescription.domain.ReservationAllocation;
import tn.esprit.pharmap.prescription.integration.ReferenceChecker;
import tn.esprit.pharmap.prescription.integration.RemoteDtos;
import tn.esprit.pharmap.prescription.messaging.PrescriptionEvents;
import tn.esprit.pharmap.prescription.repository.PrescriptionRepository;
import tn.esprit.pharmap.prescription.repository.ReservationAllocationRepository;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.DependencyUnavailable;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.InvalidPrescription;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.InvalidTransition;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.ReferenceNotFound;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.WithdrawnDrug;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrescriptionServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneId.of("Africa/Tunis"));

    private PrescriptionRepository repo;
    private ReservationAllocationRepository allocations;
    private ReferenceChecker references;
    private ApplicationEventPublisher events;
    private PrescriptionService service;

    @BeforeEach
    void setUp() {
        repo = mock(PrescriptionRepository.class);
        allocations = mock(ReservationAllocationRepository.class);
        references = mock(ReferenceChecker.class);
        events = mock(ApplicationEventPublisher.class);
        service = new PrescriptionService(repo, allocations, references, events, clock);
        when(repo.save(any(Prescription.class))).thenAnswer(inv -> {
            Prescription p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });
    }

    private static RemoteDtos.Drug drug(long id, String name, String status) {
        return new RemoteDtos.Drug(id, name, "dci", "comprimé", "500 mg", true, new BigDecimal("4.500"), status);
    }

    private static PrescriptionService.DepositCommand command(List<PrescriptionService.LineCommand> lines) {
        return new PrescriptionService.DepositCommand("patient-1", 3L, "Dr. Ben Salah",
                TODAY.minusDays(2), TODAY.plusDays(28), lines);
    }

    private static Prescription prescription(PrescriptionStatus status, LocalDate expiry, int... quantities) {
        Prescription p = new Prescription("patient-1", 3L, "Dr. Ben Salah", TODAY.minusDays(2), expiry,
                Instant.parse("2026-12-08T09:00:00Z"));
        p.setId(7L);
        long drugId = 10;
        for (int q : quantities) {
            p.addLine(new PrescriptionLine(drugId++, "Médicament", q, "1/j"));
        }
        if (status == PrescriptionStatus.VALIDATED) {
            p.markValidated(Instant.now());
        } else if (status == PrescriptionStatus.REJECTED) {
            p.markRejected("illisible", Instant.now());
        }
        return p;
    }

    // ------------------------------------------------------------------ dépôt (synchrone, 2 services)

    @Test
    void depositChecksPharmacyAndEveryDrugThenPublishesSubmitted() {
        when(references.requireDrug(10L)).thenReturn(drug(10, "Augmentin", "AVAILABLE"));
        when(references.requireDrug(11L)).thenReturn(drug(11, "Doliprane", "AVAILABLE"));

        Prescription saved = service.deposit(command(List.of(
                new PrescriptionService.LineCommand(10, 2, "matin et soir"),
                new PrescriptionService.LineCommand(11, 1, "si douleur"))));

        verify(references).requirePharmacy(3L);
        assertThat(saved.getStatus()).isEqualTo(PrescriptionStatus.PENDING);
        assertThat(saved.getLines()).extracting(PrescriptionLine::getDrugName)
                .containsExactly("Augmentin 500 mg", "Doliprane 500 mg");
        ArgumentCaptor<PrescriptionEvents.Outgoing> event = ArgumentCaptor.forClass(PrescriptionEvents.Outgoing.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().routingKey()).isEqualTo("prescription.submitted");
    }

    @Test
    void depositIsRefusedWhenADrugIsWithdrawn() {
        when(references.requireDrug(10L)).thenReturn(drug(10, "Ancien", "WITHDRAWN"));
        assertThatThrownBy(() -> service.deposit(command(List.of(new PrescriptionService.LineCommand(10, 1, null)))))
                .isInstanceOf(WithdrawnDrug.class);
        verify(repo, never()).save(any());
    }

    @Test
    void depositIsRefusedWhenThePharmacyDoesNotExist() {
        doThrow(new ReferenceNotFound("Pharmacie", 3)).when(references).requirePharmacy(3L);
        assertThatThrownBy(() -> service.deposit(command(List.of(new PrescriptionService.LineCommand(10, 1, null)))))
                .isInstanceOf(ReferenceNotFound.class);
        verify(repo, never()).save(any());
    }

    @Test
    void depositIsRefusedWhenTheCatalogIsDown() {
        when(references.requireDrug(anyLong())).thenThrow(new DependencyUnavailable("drug-catalog-service", null));
        assertThatThrownBy(() -> service.deposit(command(List.of(new PrescriptionService.LineCommand(10, 1, null)))))
                .isInstanceOf(DependencyUnavailable.class);
        verify(repo, never()).save(any());
    }

    @Test
    void depositRejectsDuplicatedDrugsAndInconsistentDates() {
        assertThatThrownBy(() -> service.deposit(command(List.of(
                new PrescriptionService.LineCommand(10, 1, null), new PrescriptionService.LineCommand(10, 2, null)))))
                .isInstanceOf(InvalidPrescription.class).hasMessageContaining("deux fois");

        PrescriptionService.DepositCommand tooLong = new PrescriptionService.DepositCommand("p", 3L, "Dr",
                TODAY, TODAY.plusMonths(4), List.of(new PrescriptionService.LineCommand(10, 1, null)));
        assertThatThrownBy(() -> service.deposit(tooLong)).isInstanceOf(InvalidPrescription.class);

        PrescriptionService.DepositCommand expired = new PrescriptionService.DepositCommand("p", 3L, "Dr",
                TODAY.minusMonths(2), TODAY.minusDays(1), List.of(new PrescriptionService.LineCommand(10, 1, null)));
        assertThatThrownBy(() -> service.deposit(expired)).isInstanceOf(InvalidPrescription.class)
                .hasMessageContaining("expiré");
    }

    // ------------------------------------------------------------------ décision du pharmacien

    @Test
    void validateMovesPendingToValidatedAndPublishesTheEvent() {
        when(repo.findWithLines(7L)).thenReturn(Optional.of(prescription(PrescriptionStatus.PENDING, TODAY.plusDays(10), 2)));

        Prescription p = service.validate(7L);

        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.VALIDATED);
        assertThat(p.getDecidedAt()).isNotNull();
        ArgumentCaptor<PrescriptionEvents.Outgoing> event = ArgumentCaptor.forClass(PrescriptionEvents.Outgoing.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().routingKey()).isEqualTo("prescription.validated");
        assertThat(event.getValue().payload()).containsEntry("prescriptionId", 7L).containsEntry("status", "VALIDATED");
    }

    @Test
    void validatingTwiceOrAnExpiredPrescriptionIsAConflict() {
        when(repo.findWithLines(7L)).thenReturn(Optional.of(prescription(PrescriptionStatus.VALIDATED, TODAY.plusDays(10), 2)));
        assertThatThrownBy(() -> service.validate(7L)).isInstanceOf(InvalidTransition.class);

        when(repo.findWithLines(8L)).thenReturn(Optional.of(prescription(PrescriptionStatus.PENDING, TODAY.minusDays(1), 2)));
        assertThatThrownBy(() -> service.validate(8L)).isInstanceOf(InvalidTransition.class).hasMessageContaining("expirée");
    }

    @Test
    void rejectRequiresAReasonAndPublishesIt() {
        when(repo.findWithLines(7L)).thenReturn(Optional.of(prescription(PrescriptionStatus.PENDING, TODAY.plusDays(10), 2)));
        assertThatThrownBy(() -> service.reject(7L, " ")).isInstanceOf(InvalidPrescription.class);

        Prescription p = service.reject(7L, "Signature du médecin absente");

        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.REJECTED);
        ArgumentCaptor<PrescriptionEvents.Outgoing> event = ArgumentCaptor.forClass(PrescriptionEvents.Outgoing.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().routingKey()).isEqualTo("prescription.rejected");
        assertThat(event.getValue().payload()).containsEntry("rejectionReason", "Signature du médecin absente");
    }

    // ------------------------------------------------------------------ couverture

    @Test
    void coverageNeedsAValidatedUnexpiredPrescriptionWithRemainingQuantity() {
        Prescription validated = prescription(PrescriptionStatus.VALIDATED, TODAY.plusDays(10), 2);
        when(repo.findWithLines(7L)).thenReturn(Optional.of(validated));
        assertThat(service.coverage(7L, 10L).covered()).isTrue();
        assertThat(service.coverage(7L, 99L).reason()).isEqualTo("Médicament non prescrit");

        validated.lineFor(10).orElseThrow().reserve(2);
        assertThat(service.coverage(7L, 10L).covered()).isFalse();

        when(repo.findWithLines(8L)).thenReturn(Optional.of(prescription(PrescriptionStatus.PENDING, TODAY.plusDays(10), 2)));
        assertThat(service.coverage(8L, 10L).covered()).isFalse();
    }

    // ------------------------------------------------------------------ événements reservation.* (asynchrone)

    @Test
    void acceptedReservationsConsumeThePrescriptionUntilItIsUsed() {
        Prescription p = prescription(PrescriptionStatus.VALIDATED, TODAY.plusDays(10), 3);
        when(repo.findCandidatesForReservation("patient-1", 3L, 10L, PrescriptionStatus.VALIDATED)).thenReturn(List.of(p));

        service.onReservationAccepted(100L, "patient-1", 3L, 10L, 2);
        assertThat(p.getLines().get(0).getReservedQuantity()).isEqualTo(2);
        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.VALIDATED);

        service.onReservationAccepted(101L, "patient-1", 3L, 10L, 5);
        assertThat(p.getLines().get(0).getReservedQuantity()).isEqualTo(3);
        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.USED);
        ArgumentCaptor<PrescriptionEvents.Outgoing> event = ArgumentCaptor.forClass(PrescriptionEvents.Outgoing.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().routingKey()).isEqualTo("prescription.used");
    }

    @Test
    void anAlreadyAllocatedReservationIsIgnored() {
        when(allocations.existsByReservationId(100L)).thenReturn(true);
        assertThat(service.onReservationAccepted(100L, "patient-1", 3L, 10L, 2)).isEmpty();
        verify(repo, never()).findCandidatesForReservation(any(), anyLong(), anyLong(), any());
    }

    @Test
    void releasingAReservationGivesTheUnitsBackAndReopensAUsedPrescription() {
        Prescription p = prescription(PrescriptionStatus.VALIDATED, TODAY.plusDays(10), 2);
        p.lineFor(10).orElseThrow().reserve(2);
        p.markUsed();
        when(allocations.findByReservationId(100L))
                .thenReturn(Optional.of(new ReservationAllocation(100L, 7L, 10L, 2, Instant.now())));
        when(repo.findWithLines(7L)).thenReturn(Optional.of(p));

        service.onReservationReleased(100L);

        assertThat(p.getLines().get(0).getReservedQuantity()).isZero();
        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.VALIDATED);
    }

    @Test
    void overduePrescriptionsExpireAndPublishAnEvent() {
        Prescription p = prescription(PrescriptionStatus.VALIDATED, TODAY.minusDays(1), 1);
        when(repo.findOverdue(any(), any())).thenReturn(List.of(p));

        assertThat(service.expireOverdue()).isEqualTo(1);
        assertThat(p.getStatus()).isEqualTo(PrescriptionStatus.EXPIRED);
        ArgumentCaptor<PrescriptionEvents.Outgoing> event = ArgumentCaptor.forClass(PrescriptionEvents.Outgoing.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().routingKey()).isEqualTo("prescription.expired");
    }
}
