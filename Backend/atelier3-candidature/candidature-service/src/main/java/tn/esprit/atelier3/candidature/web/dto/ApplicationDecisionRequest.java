package tn.esprit.atelier3.candidature.web.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.atelier3.candidature.model.ApplicationStatus;

public record ApplicationDecisionRequest(@NotNull ApplicationStatus status) {
}
