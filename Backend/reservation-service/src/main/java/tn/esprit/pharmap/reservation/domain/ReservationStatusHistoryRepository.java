package tn.esprit.pharmap.reservation.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationStatusHistoryRepository
	extends JpaRepository<ReservationStatusHistory, Long> {

	List<ReservationStatusHistory> findByReservationIdOrderByChangedAtDesc(Long reservationId);
	void deleteByReservationId(Long reservationId);
}
