package tn.esprit.pharmap.candidature.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;

import java.time.Instant;
import java.time.LocalDate;

/** Contrats JSON de l'API (entrées validées, sorties sans exposer les entités JPA). */
public final class CandidatureDtos {

    private CandidatureDtos() {
    }

    /** Adresse postale d'un candidat (clé distante, propriété du service candidat). */
    @Schema(description = "Adresse postale d'un candidat")
    public record Address(String street, String city, String postalCode, String country) {
    }

    /** Candidat tel que retourné par le service candidat (clé distante). */
    @Schema(description = "Candidat au service d'emploi Pharmap")
    public record Candidate(Long id, String firstname, String lastname, String email, Address address) {
    }

    /** Offre d'emploi telle que retournée par le service job (clé distante). */
    @Schema(description = "Offre d'emploi publiée par Pharmap")
    public record JobDto(Long id, String name, String description, Boolean available, LocalDate date) {
    }

    /** Requête de création d'une candidature. */
    @Schema(description = "Déposer une candidature sur une offre d'emploi")
    public record ApplicationRequest(
            @NotNull(message = "candidateId est obligatoire") @Positive Long candidateId,
            @NotNull(message = "jobId est obligatoire") @Positive Long jobId,
            @NotBlank(message = "motivation est obligatoire") @Size(max = 2000) String motivation,
            @PastOrPresent(message = "applicationDate ne peut pas être dans le futur") LocalDate applicationDate) {
    }

    /** Mise à jour des champs modifiables d'une candidature. */
    @Schema(description = "Mettre à jour la motivation et la date de candidature")
    public record ApplicationUpdateRequest(
            @NotBlank(message = "motivation est obligatoire") @Size(max = 2000) String motivation,
            @PastOrPresent(message = "applicationDate ne peut pas être dans le futur") LocalDate applicationDate) {
    }

    /** Décision sur une candidature : accepter ou refuser. */
    @Schema(description = "Accepter ou refuser une candidature en attente")
    public record DecisionRequest(
            @NotNull(message = "decision est obligatoire")
            ApplicationStatus decision) {
    }

    /** Représentation d'une candidature (lecture seule). */
    @Schema(description = "Candidature enregistrée")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApplicationResponse(Long id, Long candidateId, Long jobId, String motivation,
                                      LocalDate applicationDate, ApplicationStatus status,
                                      Instant appliedAt, Instant decidedAt, Candidate candidate, JobDto job) {
        public static ApplicationResponse from(Application a) {
            if (a == null) return null;
            return from(a, null, null);
        }

        public static ApplicationResponse from(Application a, Candidate candidate, JobDto job) {
            if (a == null) return null;
            return new ApplicationResponse(a.getId(), a.getCandidateId(), a.getJobId(), a.getMotivation(),
                    a.getApplicationDate(), a.getStatus(), a.getAppliedAt(), a.getDecidedAt(), candidate, job);
        }
    }
}
