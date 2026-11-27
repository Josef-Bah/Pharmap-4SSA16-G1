package tn.esprit.pharmap.pharmacy.web.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record OpeningHoursResponse(Long id, DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime) {
}
