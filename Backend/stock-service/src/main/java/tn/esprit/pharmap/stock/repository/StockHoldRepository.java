package tn.esprit.pharmap.stock.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.domain.StockHold;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface StockHoldRepository extends JpaRepository<StockHold, Long> {

    Optional<StockHold> findByReservationId(Long reservationId);

    boolean existsByStockItemId(Long stockItemId);

    List<StockHold> findByStatusAndExpiresAtBefore(HoldStatus status, Instant instant, Pageable pageable);
}
