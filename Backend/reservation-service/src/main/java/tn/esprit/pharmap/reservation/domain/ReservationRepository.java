package tn.esprit.pharmap.reservation.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

	List<Reservation> findByPatientKeycloakIdOrderByCreatedAtDesc(String patientKeycloakId);

	List<Reservation> findByPharmacyIdAndStatusOrderByCreatedAtDesc(Long pharmacyId, ReservationStatus status);

	List<Reservation> findByPharmacyIdOrderByCreatedAtDesc(Long pharmacyId);

	List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant expiresAt);

	List<Reservation> findByStatusInAndExpiresAtBefore(
		java.util.Collection<ReservationStatus> statuses, Instant expiresAt);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.id = :id")
	Optional<Reservation> findLockedById(@Param("id") Long id);
}
