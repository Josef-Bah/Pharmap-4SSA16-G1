package tn.esprit.pharmap.candidature.integration;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.Candidate;

/** Client synchrone vers candidat-service (résolu via Eureka, ou via l'URL de configuration). */
@FeignClient(name = "CANDIDAT", contextId = "candidatClient", url = "${pharmap.clients.candidat.url:}")
public interface CandidatClient {

    @GetMapping("/mic1/candidates/{id}")
    Candidate getCandidat(@PathVariable("id") long id);
}
