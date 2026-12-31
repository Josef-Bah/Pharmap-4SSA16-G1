package tn.esprit.pharmap.pharmacy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.pharmacy.entity.Pharmacy;

import java.util.List;

public interface PharmacyRepository extends JpaRepository<Pharmacy, Long> {

    List<Pharmacy> findByActiveTrueOrderByNameAsc();

    List<Pharmacy> findByCityIgnoreCaseAndActiveTrueOrderByNameAsc(String city);
}
