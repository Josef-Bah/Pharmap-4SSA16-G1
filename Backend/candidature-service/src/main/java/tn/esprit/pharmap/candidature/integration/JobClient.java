package tn.esprit.pharmap.candidature.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.JobDto;

/** Client synchrone vers job-service (résolu via Eureka, ou via l'URL de configuration). */
@FeignClient(name = "JOB", contextId = "jobClient", url = "${pharmap.clients.job.url:}",
        fallbackFactory = JobClientFallbackFactory.class)
public interface JobClient {

    @GetMapping("/api/jobs/{id}")
    JobDto getJob(@PathVariable("id") long id);
}
