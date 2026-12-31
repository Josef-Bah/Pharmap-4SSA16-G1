package tn.esprit.pharmap.prescription.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.domain.PrescriptionStatus;
import tn.esprit.pharmap.prescription.service.PrescriptionService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contrats JSON de l'API (entrées validées, sorties sans exposer les entités JPA). */
public final class PrescriptionDtos {

    private PrescriptionDtos() {
    }

    @Schema(description = "Ligne d'une ordonnance à déposer")
    public record LineRequest(
            @Schema(example = "1") @NotNull(message = "drugId est obligatoire") @Positive Long drugId,
            @Schema(example = "2") @NotNull(message = "quantity est obligatoire")
            @Min(value = 1, message = "quantity doit être >= 1") @Max(value = 50, message = "quantity doit être <= 50") Integer quantity,
            @Schema(example = "1 comprimé matin et soir pendant 7 jours")
            @Size(max = 300, message = "posology : 300 caractères au plus") String posology) {
    }

    @Schema(description = "Dépôt d'une ordonnance par un patient")
    public record CreatePrescriptionRequest(
            @Schema(example = "1") @NotNull(message = "pharmacyId est obligatoire") @Positive Long pharmacyId,
            @Schema(example = "Dr. Amira Ben Salah") @NotBlank(message = "doctorName est obligatoire")
            @Size(max = 120) String doctorName,
            @Schema(example = "2026-12-08") @NotNull(message = "issueDate est obligatoire") LocalDate issueDate,
            @Schema(example = "2027-01-08") @NotNull(message = "expiryDate est obligatoire") LocalDate expiryDate,
            @NotEmpty(message = "au moins une ligne est obligatoire") @Size(max = 20) List<@Valid LineRequest> lines) {

        public PrescriptionService.DepositCommand toCommand(String patientKeycloakId) {
            return new PrescriptionService.DepositCommand(patientKeycloakId, pharmacyId, doctorName, issueDate, expiryDate,
                    lines.stream().map(l -> new PrescriptionService.LineCommand(l.drugId(), l.quantity(), l.posology())).toList());
        }
    }

    @Schema(description = "Motif du rejet")
    public record RejectRequest(
            @Schema(example = "Ordonnance illisible, merci de la redéposer")
            @NotBlank(message = "reason est obligatoire") @Size(max = 500) String reason) {
    }

    @Schema(description = "Ligne d'ordonnance")
    public record LineResponse(Long id, long drugId, String drugName, int quantity, String posology,
                               int reservedQuantity, int remainingQuantity) {
        static LineResponse from(PrescriptionLine l) {
            return new LineResponse(l.getId(), l.getDrugId(), l.getDrugName(), l.getQuantity(), l.getPosology(),
                    l.getReservedQuantity(), l.remaining());
        }
    }

    @Schema(description = "Ordonnance")
    public record PrescriptionResponse(Long id, String patientKeycloakId, Long pharmacyId, String doctorName,
                                       LocalDate issueDate, LocalDate expiryDate, PrescriptionStatus status,
                                       String rejectionReason, Instant createdAt, Instant decidedAt,
                                       List<LineResponse> lines) {
        public static PrescriptionResponse from(Prescription p) {
            return new PrescriptionResponse(p.getId(), p.getPatientKeycloakId(), p.getPharmacyId(), p.getDoctorName(),
                    p.getIssueDate(), p.getExpiryDate(), p.getStatus(), p.getRejectionReason(), p.getCreatedAt(),
                    p.getDecidedAt(), p.getLines().stream().map(LineResponse::from).toList());
        }
    }
}
