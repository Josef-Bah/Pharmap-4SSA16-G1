package tn.esprit.pharmap.pharmacy.web.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Duty period, both bounds inclusive. */
public record DutyRequest(@NotNull LocalDate startDate, @NotNull LocalDate endDate) {
}
