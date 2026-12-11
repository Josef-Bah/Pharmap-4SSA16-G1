package tn.esprit.atelier3.job.web;

import java.time.LocalDate;

public record JobRequest(
        String name,
        String description,
        boolean available,
        LocalDate date,
        Long categoryId) {
}
