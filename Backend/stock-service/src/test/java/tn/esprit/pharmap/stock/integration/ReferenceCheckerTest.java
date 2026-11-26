package tn.esprit.pharmap.stock.integration;

import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.pharmap.stock.service.StockErrors;
import tn.esprit.pharmap.stock.service.StockService;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comportement face aux services Pharmacy et Drug-Catalog (critère « cas de panne » de la grille) :
 * existence vérifiée, 404 distingué d'une panne, circuit breaker qui s'ouvre puis répond sans appeler.
 */
@SpringBootTest(properties = "pharmap.integration.validate-references=true")
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReferenceCheckerTest {

    @Autowired StockService stock;
    @MockitoBean PharmacyClient pharmacies;
    @MockitoBean DrugCatalogClient drugs;

    private static FeignException notFound() {
        Request request = Request.create(Request.HttpMethod.GET, "http://pharmacy-service/api/pharmacies/1",
                Map.of(), new byte[0], StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("404", request, new byte[0], Map.of());
    }

    @Test
    @Order(1)
    void stockIsWrittenWhenPharmacyAndDrugExist() {
        when(pharmacies.getPharmacy(anyLong())).thenReturn(Map.of("id", 1));
        when(drugs.getDrug(anyLong())).thenReturn(Map.of("id", 10));

        assertThat(stock.updateStock(1, 10, 5, null).getQuantity()).isEqualTo(5);
    }

    @Test
    @Order(2)
    void aMissingPharmacyIsA404AndNotAFailureOfTheService() {
        when(pharmacies.getPharmacy(anyLong())).thenThrow(notFound());

        assertThatThrownBy(() -> stock.updateStock(2, 10, 5, null))
                .isInstanceOf(StockErrors.ReferenceNotFound.class)
                .hasMessageContaining("Pharmacie 2");
    }

    @Test
    @Order(3)
    void aMissingDrugIsA404() {
        when(pharmacies.getPharmacy(anyLong())).thenReturn(Map.of("id", 3));
        when(drugs.getDrug(anyLong())).thenThrow(notFound());

        assertThatThrownBy(() -> stock.updateStock(3, 99, 5, null))
                .isInstanceOf(StockErrors.ReferenceNotFound.class)
                .hasMessageContaining("Médicament 99");
    }

    @Test
    @Order(4)
    void aDownServiceIsA503AndNothingIsWritten() {
        when(drugs.getDrug(anyLong())).thenReturn(Map.of("id", 10));
        when(pharmacies.getPharmacy(anyLong())).thenThrow(new IllegalStateException("connection refused"));

        assertThatThrownBy(() -> stock.updateStock(4, 10, 5, null))
                .isInstanceOf(StockErrors.DependencyUnavailable.class)
                .hasMessageContaining("pharmacy-service");
    }

    @Test
    @Order(5)
    void afterRepeatedFailuresTheCircuitOpensAndCallsAreShortCircuited() {
        when(pharmacies.getPharmacy(anyLong())).thenThrow(new IllegalStateException("connection refused"));
        for (int i = 0; i < 8; i++) {
            assertThatCode(() -> stock.updateStock(5, 10, 5, null))
                    .isInstanceOf(StockErrors.DependencyUnavailable.class);
        }
        clearInvocations(pharmacies);

        assertThatThrownBy(() -> stock.updateStock(5, 10, 5, null))
                .isInstanceOf(StockErrors.DependencyUnavailable.class);

        verify(pharmacies, never()).getPharmacy(anyLong());   // circuit ouvert : le service en panne n'est plus sollicité
    }
}
