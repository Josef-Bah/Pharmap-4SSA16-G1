package tn.esprit.atelier3.candidature.web.dto;

import java.time.LocalDate;

public record ApplicationSummaryResponse(
        Long id,
        Long candidateId,
        Long jobId,
        String motivation,
        LocalDate applicationDate) {
}
