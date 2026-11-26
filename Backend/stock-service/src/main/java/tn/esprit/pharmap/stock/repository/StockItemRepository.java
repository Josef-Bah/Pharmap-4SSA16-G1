package tn.esprit.pharmap.stock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.pharmap.stock.domain.StockItem;

import java.util.List;
import java.util.Optional;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    Optional<StockItem> findByPharmacyIdAndDrugId(Long pharmacyId, Long drugId);

    List<StockItem> findByPharmacyIdOrderByDrugIdAsc(Long pharmacyId);

    /** Articles ayant au moins {@code minAvailable} unités réservables, les mieux fournis d'abord. */
    @Query("""
            select s from StockItem s
            where s.drugId = :drugId and (s.quantity - s.reservedQuantity) >= :minAvailable
            order by (s.quantity - s.reservedQuantity) desc, s.pharmacyId asc
            """)
    List<StockItem> findAvailableByDrug(@Param("drugId") Long drugId, @Param("minAvailable") int minAvailable);
}
