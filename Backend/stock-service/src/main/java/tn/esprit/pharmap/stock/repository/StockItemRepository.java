package tn.esprit.pharmap.stock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.stock.entity.StockItem;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    List<StockItem> findByDrugId(Long drugId);

    List<StockItem> findByDrugIdIn(Collection<Long> drugIds);

    Optional<StockItem> findByPharmacyIdAndDrugId(Long pharmacyId, Long drugId);
}
