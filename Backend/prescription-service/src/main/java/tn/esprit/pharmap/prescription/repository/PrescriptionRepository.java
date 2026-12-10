package tn.esprit.pharmap.prescription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionStatus;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    /** Charge l'ordonnance et ses lignes en une seule requête (open-in-view est désactivé). */
    @Query("select distinct p from Prescription p left join fetch p.lines where p.id = :id")
    Optional<Prescription> findWithLines(@Param("id") Long id);

    @Query("select distinct p from Prescription p left join fetch p.lines "
            + "where p.patientKeycloakId = :patient order by p.createdAt desc")
    List<Prescription> findByPatient(@Param("patient") String patientKeycloakId);

    @Query("select distinct p from Prescription p left join fetch p.lines "
            + "where p.pharmacyId = :pharmacyId and (:status is null or p.status = :status) order by p.createdAt asc")
    List<Prescription> findByPharmacy(@Param("pharmacyId") Long pharmacyId, @Param("status") PrescriptionStatus status);

    /** Ordonnances validées d'un patient, pour une pharmacie, qui prescrivent un médicament donné. */
    @Query("select distinct p from Prescription p join fetch p.lines l "
            + "where p.patientKeycloakId = :patient and p.pharmacyId = :pharmacyId and p.status = :status "
            + "and exists (select 1 from PrescriptionLine x where x.prescription = p and x.drugId = :drugId) "
            + "order by p.expiryDate asc")
    List<Prescription> findCandidatesForReservation(@Param("patient") String patientKeycloakId,
                                                    @Param("pharmacyId") Long pharmacyId,
                                                    @Param("drugId") long drugId,
                                                    @Param("status") PrescriptionStatus status);

    @Query("select distinct p from Prescription p left join fetch p.lines "
            + "where p.status in :statuses and p.expiryDate < :today")
    List<Prescription> findOverdue(@Param("statuses") Collection<PrescriptionStatus> statuses,
                                   @Param("today") LocalDate today);

    long countByStatus(PrescriptionStatus status);

    long countByStatusAndCreatedAtBefore(PrescriptionStatus status, java.time.Instant before);
}
