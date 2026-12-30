package tn.esprit.pharmap.pharmacy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.pharmacy.domain.Pharmacy;

import java.util.List;

public interface PharmacyRepository extends JpaRepository<Pharmacy, Long> {

    List<Pharmacy> findByCityIgnoreCaseOrderByNameAsc(String city);
}
