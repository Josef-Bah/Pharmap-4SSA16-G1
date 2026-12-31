package tn.esprit.pharmap.drugcatalog.dto;

import jakarta.validation.constraints.NotNull;

public record EquivalenceRequest(
        @NotNull(message = "equivalentDrugId is mandatory")
        Long equivalentDrugId
) {}
