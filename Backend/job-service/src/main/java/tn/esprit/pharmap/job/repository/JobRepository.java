package tn.esprit.pharmap.job.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmap.job.domain.Job;

public interface JobRepository extends JpaRepository<Job, Long> {
}
