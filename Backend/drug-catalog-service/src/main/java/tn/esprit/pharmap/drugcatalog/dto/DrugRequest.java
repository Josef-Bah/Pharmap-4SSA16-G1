package tn.esprit.pharmap.drugcatalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DrugRequest(
        @NotBlank(message = "Brand name is mandatory")
        String brandName,

        @NotBlank(message = "DCI is mandatory")
        String dci,

        @NotBlank(message = "Pharmaceutical form is mandatory")
        String form,

        @NotBlank(message = "Dosage is mandatory")
        String dosage,

        @NotBlank(message = "Laboratory is mandatory")
        String laboratory,

        boolean requiresPrescription,

        @NotNull(message = "Price is mandatory")
        @DecimalMin(value = "0.0", message = "Price must be non-negative")
        BigDecimal price,

        Long categoryId
) {}
