package tn.esprit.atelier3.job.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.atelier3.job.model.Job;

public interface JobRepository extends JpaRepository<Job, Long> {
}
