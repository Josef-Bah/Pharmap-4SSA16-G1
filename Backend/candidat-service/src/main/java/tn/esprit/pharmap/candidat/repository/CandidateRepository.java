package tn.esprit.pharmap.candidat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.candidat.domain.Candidate;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
}
