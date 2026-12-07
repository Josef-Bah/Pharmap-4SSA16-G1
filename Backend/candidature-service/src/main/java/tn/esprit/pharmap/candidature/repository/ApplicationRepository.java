package tn.esprit.pharmap.candidature.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;

import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    Optional<Application> findByCandidateIdAndJobId(Long candidateId, Long jobId);

    @Query("""
            select a from Application a
            where (:candidateId is null or a.candidateId = :candidateId)
              and (:jobId is null or a.jobId = :jobId)
              and (:status is null or a.status = :status)
            order by a.appliedAt desc
            """)
    List<Application> findByFilters(@Param("candidateId") Long candidateId,
                                    @Param("jobId") Long jobId,
                                    @Param("status") ApplicationStatus status);

    /** Candidatures d'un candidat, les plus récentes d'abord. */
    List<Application> findByCandidateIdOrderByAppliedAtDesc(Long candidateId);

    /** Candidatures sur une offre, les plus récentes d'abord. */
    List<Application> findByJobIdOrderByAppliedAtDesc(Long jobId);

    @Query("select a from Application a where a.status = :status order by a.appliedAt desc")
    List<Application> findByStatusOrderByAppliedAtDesc(@Param("status") ApplicationStatus status);

    long countByCandidateIdAndStatus(Long candidateId, ApplicationStatus status);
}
