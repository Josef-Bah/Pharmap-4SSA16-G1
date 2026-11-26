package tn.esprit.pharmap.stock.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.stock.domain.StockMovement;

import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    boolean existsByStockItemId(Long stockItemId);

    List<StockMovement> findByStockItemIdOrderByCreatedAtDescIdDesc(Long stockItemId, Pageable pageable);
}
