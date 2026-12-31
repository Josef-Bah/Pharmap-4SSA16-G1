package tn.esprit.pharmap.drugcatalog.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoryRequest(
        @NotBlank(message = "Category name is mandatory")
        String name
) {}
