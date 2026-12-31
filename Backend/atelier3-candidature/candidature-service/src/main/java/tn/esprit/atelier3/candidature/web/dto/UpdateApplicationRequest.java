package tn.esprit.atelier3.candidature.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public record UpdateApplicationRequest(
        @NotBlank String motivation,
        @NotNull @PastOrPresent LocalDate applicationDate) {
}
