package tn.esprit.pharmap.candidature.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ApplicationRepositoryTest {

    @Autowired
    private ApplicationRepository applications;

    @Test
    void filtersCanBeCombinedAndOmitted() {
        applications.saveAndFlush(new Application(1L, 10L, "Motivation A",
                LocalDate.parse("2026-11-11"), Instant.parse("2026-11-11T10:00:00Z")));
        applications.saveAndFlush(new Application(1L, 11L, "Motivation B",
                LocalDate.parse("2026-11-12"), Instant.parse("2026-11-12T10:00:00Z")));
        applications.saveAndFlush(new Application(2L, 10L, "Motivation C",
                LocalDate.parse("2026-11-13"), Instant.parse("2026-11-13T10:00:00Z")));

        assertThat(applications.findByFilters(1L, 10L, ApplicationStatus.PENDING)).hasSize(1);
        assertThat(applications.findByFilters(1L, null, null)).hasSize(2);
        assertThat(applications.findByFilters(null, null, null)).hasSize(3);
    }
}
