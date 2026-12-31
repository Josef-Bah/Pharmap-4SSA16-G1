package tn.esprit.pharmap.drugcatalog.dto;

import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;

import java.math.BigDecimal;

public record DrugResponse(
        Long id,
        String brandName,
        String dci,
        String form,
        String dosage,
        String laboratory,
        boolean requiresPrescription,
        BigDecimal price,
        DrugStatus status,
        Long categoryId,
        String categoryName
) {}
