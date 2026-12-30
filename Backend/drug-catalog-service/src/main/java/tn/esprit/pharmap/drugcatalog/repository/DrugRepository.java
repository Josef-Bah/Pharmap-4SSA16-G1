package tn.esprit.pharmap.drugcatalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.pharmap.drugcatalog.domain.Drug;

import java.util.List;

public interface DrugRepository extends JpaRepository<Drug, Long> {

    @Query("""
            select d from Drug d
            where (:search is null
                or lower(d.brandName) like lower(concat('%', :search, '%'))
                or lower(d.dci) like lower(concat('%', :search, '%')))
              and (:categoryId is null or d.categoryId = :categoryId)
            order by d.brandName
            """)
    List<Drug> search(@Param("search") String search, @Param("categoryId") Long categoryId);
}
