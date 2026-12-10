package tn.esprit.pharmap.prescription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.prescription.domain.ReservationAllocation;

import java.util.Optional;

public interface ReservationAllocationRepository extends JpaRepository<ReservationAllocation, Long> {

    Optional<ReservationAllocation> findByReservationId(long reservationId);

    boolean existsByReservationId(long reservationId);
}
