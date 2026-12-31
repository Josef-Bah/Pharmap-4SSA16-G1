package tn.esprit.atelier3.candidature.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.atelier3.candidature.model.Application;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);

    List<Application> findAllByOrderByIdAsc();

    List<Application> findAllByCandidateIdOrderByIdAsc(Long candidateId);

    List<Application> findAllByJobIdOrderByIdAsc(Long jobId);

    List<Application> findAllByCandidateIdAndJobIdOrderByIdAsc(Long candidateId, Long jobId);
}
