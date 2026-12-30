package tn.esprit.pharmap.reservation.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReservationStockHoldRepository
	extends JpaRepository<ReservationStockHold, Long> {

	Optional<ReservationStockHold> findByReservationId(Long reservationId);
	void deleteByReservationId(Long reservationId);
}
