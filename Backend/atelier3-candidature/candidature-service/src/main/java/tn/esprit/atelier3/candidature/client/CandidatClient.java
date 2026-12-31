package tn.esprit.atelier3.candidature.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "CANDIDAT", contextId = "candidatClient")
public interface CandidatClient {

    @GetMapping("/mic1/candidates/{id}")
    CandidateDto getCandidate(@PathVariable("id") Long id);
}
