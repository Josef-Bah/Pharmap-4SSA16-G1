package tn.esprit.pharmap.pharmacy.web.dto;

import java.time.LocalDate;

public record DutyResponse(Long id, Long pharmacyId, LocalDate startDate, LocalDate endDate) {
}
