package tn.esprit.pharmap.drugcatalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmap.drugcatalog.entity.Equivalence;

import java.util.List;

@Repository
public interface EquivalenceRepository extends JpaRepository<Equivalence, Long> {

    @Query("SELECT e FROM Equivalence e WHERE e.drugId = :id OR e.equivalentDrugId = :id")
    List<Equivalence> findEquivalencesForDrug(@Param("id") Long id);

    boolean existsByDrugIdAndEquivalentDrugId(Long drugId, Long equivalentDrugId);
}
