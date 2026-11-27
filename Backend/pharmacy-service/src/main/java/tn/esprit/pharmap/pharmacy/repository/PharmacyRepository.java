package tn.esprit.pharmap.pharmacy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.pharmap.pharmacy.model.Pharmacy;

import java.time.LocalDate;
import java.util.List;

public interface PharmacyRepository extends JpaRepository<Pharmacy, Long> {

    List<Pharmacy> findAllByOrderByNameAsc();

    List<Pharmacy> findByCityIgnoreCaseOrderByNameAsc(String city);

    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);

    boolean existsByLicenseNumberIgnoreCaseAndIdNot(String licenseNumber, Long id);

    /** Cheap SQL pre-filter for "nearby": the exact distance is then computed in memory. */
    @Query("""
            select p from Pharmacy p
            where p.latitude between :minLat and :maxLat
              and p.longitude between :minLng and :maxLng
            """)
    List<Pharmacy> findInBoundingBox(@Param("minLat") double minLat,
                                     @Param("maxLat") double maxLat,
                                     @Param("minLng") double minLng,
                                     @Param("maxLng") double maxLng);

    @Query("""
            select distinct p from Pharmacy p join p.dutySchedules d
            where :date between d.startDate and d.endDate
            order by p.name
            """)
    List<Pharmacy> findOnDuty(@Param("date") LocalDate date);
}
