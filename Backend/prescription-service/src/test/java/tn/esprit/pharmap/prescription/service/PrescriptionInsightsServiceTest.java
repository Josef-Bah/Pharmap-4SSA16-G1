package tn.esprit.pharmap.prescription.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.integration.DrugCatalogClient;
import tn.esprit.pharmap.prescription.integration.PharmacyClient;
import tn.esprit.pharmap.prescription.integration.RemoteCalls;
import tn.esprit.pharmap.prescription.integration.RemoteDtos;
import tn.esprit.pharmap.prescription.integration.StockClient;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.DependencyUnavailable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrescriptionInsightsServiceTest {

    private PrescriptionService prescriptions;
    private DrugCatalogClient drugs;
    private PharmacyClient pharmacies;
    private StockClient stocks;
    private PrescriptionInsightsService insights;

    /** Circuit breaker « transparent » : exécute l'appel et applique le fallback en cas d'exception. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static CircuitBreakerFactory<?, ?> passThroughBreakers() {
        CircuitBreakerFactory factory = mock(CircuitBreakerFactory.class);
        CircuitBreaker breaker = new CircuitBreaker() {
            @Override
            public <T> T run(Supplier<T> toRun, Function<Throwable, T> fallback) {
                try {
                    return toRun.get();
                } catch (RuntimeException e) {
                    return fallback.apply(e);
                }
            }
        };
        when(factory.create(anyString())).thenReturn(breaker);
        return factory;
    }

    @BeforeEach
    void setUp() {
        prescriptions = mock(PrescriptionService.class);
        drugs = mock(DrugCatalogClient.class);
        pharmacies = mock(PharmacyClient.class);
        stocks = mock(StockClient.class);
        insights = new PrescriptionInsightsService(prescriptions, drugs, pharmacies, stocks,
                new RemoteCalls(passThroughBreakers()));

        Prescription p = new Prescription("patient-1", 1L, "Dr", LocalDate.of(2026, 12, 8), LocalDate.of(2027, 1, 8),
                Instant.parse("2026-12-08T09:00:00Z"));
        p.setId(7L);
        p.addLine(new PrescriptionLine(10, "Augmentin 1 g", 2, "matin et soir"));
        p.addLine(new PrescriptionLine(11, "Doliprane 1000 mg", 3, "si douleur"));
        when(prescriptions.getFor(any(Long.class), any())).thenReturn(p);
    }

    private static RemoteDtos.Drug drug(long id, String name, String price, String status, boolean prescription) {
        return new RemoteDtos.Drug(id, name, "dci", "comprimé", null, prescription,
                price == null ? null : new BigDecimal(price), status);
    }

    @Test
    void quoteMultipliesCurrentPricesAndWarnsAboutOverTheCounterDrugs() {
        when(drugs.getDrug(10)).thenReturn(drug(10, "Augmentin", "12.500", "AVAILABLE", true));
        when(drugs.getDrug(11)).thenReturn(drug(11, "Doliprane", "2.300", "AVAILABLE", false));

        PrescriptionInsightsService.Quote quote = insights.quote(7L, null);

        assertThat(quote.total()).isEqualByComparingTo("31.900");
        assertThat(quote.pricedLines()).isEqualTo(2);
        assertThat(quote.warnings()).anyMatch(w -> w.contains("Doliprane") && w.contains("vente libre"));
    }

    @Test
    void genericsKeepOnlyCheaperMarketedEquivalentsSortedBySaving() {
        when(drugs.getDrug(10)).thenReturn(drug(10, "Augmentin", "12.500", "AVAILABLE", true));
        when(drugs.getDrug(11)).thenReturn(drug(11, "Doliprane", "2.300", "AVAILABLE", false));
        when(drugs.getEquivalents(10)).thenReturn(List.of(
                drug(20, "Amoxiclav", "9.000", "AVAILABLE", true),
                drug(21, "Augmaxcil", "7.500", "AVAILABLE", true),
                drug(22, "Retiré", "1.000", "WITHDRAWN", true),
                drug(23, "Plus cher", "15.000", "AVAILABLE", true)));
        when(drugs.getEquivalents(11)).thenReturn(List.of());

        PrescriptionInsightsService.GenericsReport report = insights.cheaperGenerics(7L, null);

        assertThat(report.suggestions()).hasSize(1);
        assertThat(report.suggestions().get(0).options())
                .extracting(PrescriptionInsightsService.GenericOption::drugId).containsExactly(21L, 20L);
        assertThat(report.maxTotalSaving()).isEqualByComparingTo("10.000"); // (12.5 - 7.5) x 2
    }

    @Test
    void availabilityProposesAlternativePharmaciesForMissingLines() {
        when(drugs.getDrug(10)).thenReturn(drug(10, "Augmentin", "12.500", "AVAILABLE", true));
        when(drugs.getDrug(11)).thenReturn(drug(11, "Doliprane", "2.300", "AVAILABLE", false));
        when(stocks.stockOfPharmacy(1)).thenReturn(List.of(
                new RemoteDtos.StockItem(1L, 1L, 10L, 5, 0, 5, "AVAILABLE"),
                new RemoteDtos.StockItem(2L, 1L, 11L, 1, 0, 1, "LOW")));
        when(stocks.pharmaciesHaving(11, 3)).thenReturn(List.of(
                new RemoteDtos.StockItem(3L, 2L, 11L, 10, 0, 10, "AVAILABLE")));
        when(pharmacies.getPharmacy(1)).thenReturn(new RemoteDtos.Pharmacy(1L, "Pharmacie Centrale", "", "Tunis", "71"));
        when(pharmacies.getPharmacy(2)).thenReturn(new RemoteDtos.Pharmacy(2L, "Pharmacie du Lac", "", "Tunis", "72"));

        PrescriptionInsightsService.Availability a = insights.availability(7L, null);

        assertThat(a.fullyAvailableAtTarget()).isFalse();
        assertThat(a.linesAvailable()).isEqualTo(1);
        assertThat(a.lines().get(1).alternatives()).singleElement()
                .satisfies(alt -> assertThat(alt.name()).isEqualTo("Pharmacie du Lac"));
        assertThat(a.advice()).contains("Pharmacie du Lac");
    }

    @Test
    void availabilityAnswers503WhenStockServiceIsDown() {
        when(stocks.stockOfPharmacy(1)).thenThrow(new RuntimeException("Connection refused"));
        assertThatThrownBy(() -> insights.availability(7L, null)).isInstanceOf(DependencyUnavailable.class);
    }
}
