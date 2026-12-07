package tn.esprit.atelier3.candidature.web.dto;

import tn.esprit.atelier3.candidature.client.CandidateDto;
import tn.esprit.atelier3.candidature.client.JobDto;

import java.time.LocalDate;

public record ApplicationDetailsResponse(
        Long id,
        Long candidateId,
        Long jobId,
        String motivation,
        LocalDate applicationDate,
        CandidateDto candidate,
        JobDto job) {
}
