package tn.esprit.pharmap.candidature.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Entité JPA représentant une candidature (atelier 3).
 * Utilise un verrouillage optimiste (@Version) et une contrainte d'unicité
 * pour empêcher un candidat de postuler deux fois sur la même offre.
 */
@Entity
@Table(name = "application",
       uniqueConstraints = @UniqueConstraint(name = "uk_application_candidate_job", columnNames = {"candidate_id", "job_id"}),
       indexes = @Index(name = "idx_application_candidate", columnList = "candidate_id"))
@Getter
@Setter
@NoArgsConstructor
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false, length = 2000)
    private String motivation;

    @Column(name = "application_date", nullable = false)
    private LocalDate applicationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private Instant appliedAt;

    private Instant decidedAt;

    @Version
    private Integer version;

    public Application(Long candidateId, Long jobId, String motivation, LocalDate applicationDate, Instant appliedAt) {
        this.candidateId = candidateId;
        this.jobId = jobId;
        this.motivation = motivation;
        this.applicationDate = applicationDate;
        this.appliedAt = appliedAt;
        this.status = ApplicationStatus.PENDING;
    }
}
