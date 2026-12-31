package tn.esprit.pharmap.drugcatalog.dto;

public record CategoryResponse(
        Long id,
        String name,
        int drugsCount
) {}
