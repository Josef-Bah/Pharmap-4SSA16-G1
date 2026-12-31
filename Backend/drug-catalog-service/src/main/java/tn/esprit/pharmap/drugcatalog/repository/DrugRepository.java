package tn.esprit.pharmap.drugcatalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmap.drugcatalog.entity.Drug;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;

import java.util.List;

@Repository
public interface DrugRepository extends JpaRepository<Drug, Long> {

    List<Drug> findByCategoryId(Long categoryId);

    List<Drug> findByStatus(DrugStatus status);

    @Query("SELECT d FROM Drug d WHERE " +
           "(:search IS NULL OR LOWER(d.brandName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "                  OR LOWER(d.dci) LIKE LOWER(CONCAT('%', :search, '%'))) AND " +
           "(:categoryId IS NULL OR d.category.id = :categoryId)")
    List<Drug> searchDrugs(@Param("search") String search, @Param("categoryId") Long categoryId);

    boolean existsByBrandNameIgnoreCaseAndDosageIgnoreCase(String brandName, String dosage);
}
