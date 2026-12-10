package tn.esprit.pharmap.stock.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.pharmap.stock.domain.StockHold;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.service.StockErrors;
import tn.esprit.pharmap.stock.service.StockService;
import tn.esprit.pharmap.stock.service.StockService.HoldResult;
import tn.esprit.pharmap.stock.web.error.GlobalExceptionHandler;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrat HTTP de l'API : codes de statut et format JSON, sans base de données. */
class StockControllerTest {

    private StockService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(StockService.class);
        mvc = MockMvcBuilders.standaloneSetup(new StockController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static StockItem item(int quantity, int reserved) {
        StockItem item = new StockItem(1L, 10L, 5, Instant.parse("2026-11-11T10:00:00Z"));
        item.setId(7L);
        item.setQuantity(quantity);
        item.setReservedQuantity(reserved);
        return item;
    }

    private static HoldResult holdResult(boolean replayed) {
        StockItem item = item(10, 4);
        StockHold hold = new StockHold(100L, 7L, 4, Instant.parse("2026-11-11T10:00:00Z"),
                Instant.parse("2026-11-11T12:05:00Z"));
        return new HoldResult(hold, item, replayed);
    }

    private static final String VALID_HOLD =
            "{\"reservationId\":100,\"pharmacyId\":1,\"drugId\":10,\"quantity\":4}";

    @Test
    void searchReturnsTheAvailablePharmacies() throws Exception {
        when(service.findAvailable(10L, 1)).thenReturn(List.of(item(10, 4)));

        mvc.perform(get("/api/stocks").param("drugId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pharmacyId").value(1))
                .andExpect(jsonPath("$[0].available").value(6))
                .andExpect(jsonPath("$[0].level").value("AVAILABLE"));
    }

    @Test
    void searchWithoutDrugIdIsABadRequest() throws Exception {
        mvc.perform(get("/api/stocks"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Paramètre obligatoire manquant : drugId"));
    }

    @Test
    void checkAvailabilityReturnsThePurchaseDecision() throws Exception {
        when(service.checkAvailability(1L, 10L, 4))
                .thenReturn(new StockService.AvailabilityCheck(1, 10, 4, 6, true));

        mvc.perform(post("/api/stocks/check-availability").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pharmacyId\":1,\"drugId\":10,\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(6))
                .andExpect(jsonPath("$.sufficient").value(true));
    }

    @Test
    void checkAvailabilityRejectsAZeroRequestedQuantity() throws Exception {
        mvc.perform(post("/api/stocks/check-availability").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pharmacyId\":1,\"drugId\":10,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.quantity").exists());
    }

    @Test
    void searchWithANonNumericDrugIdIsABadRequest() throws Exception {
        mvc.perform(get("/api/stocks").param("drugId", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void holdReturns200WithTheHoldState() throws Exception {
        when(service.hold(any())).thenReturn(holdResult(false));

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(VALID_HOLD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value(100))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.replayed").value(false))
                .andExpect(jsonPath("$.availableAfter").value(6));
    }

    @Test
    void aReplayedHoldIsFlagged() throws Exception {
        when(service.hold(any())).thenReturn(holdResult(true));

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(VALID_HOLD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true));
    }

    @Test
    void holdWithAZeroQuantityIsRejectedWithTheFieldName() throws Exception {
        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationId\":100,\"pharmacyId\":1,\"drugId\":10,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.quantity").exists());
    }

    @Test
    void holdWithMissingFieldsListsEveryOne() throws Exception {
        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.reservationId").exists())
                .andExpect(jsonPath("$.details.pharmacyId").exists())
                .andExpect(jsonPath("$.details.drugId").exists())
                .andExpect(jsonPath("$.details.quantity").exists());
    }

    @Test
    void holdWithMalformedJsonIsABadRequest() throws Exception {
        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void insufficientStockIsA409ThatTellsWhatIsAvailable() throws Exception {
        when(service.hold(any())).thenThrow(new StockErrors.InsufficientStock(4, 3));

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(VALID_HOLD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details.requested").value(4))
                .andExpect(jsonPath("$.details.available").value(3))
                .andExpect(jsonPath("$.path").value("/api/stocks/hold"));
    }

    @Test
    void holdOnAnUnknownStockIsA404() throws Exception {
        when(service.hold(any())).thenThrow(new StockErrors.StockNotFound(1, 10));

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(VALID_HOLD))
                .andExpect(status().isNotFound());
    }

    @Test
    void releaseAndConfirmReturnTheHoldState() throws Exception {
        when(service.release(100L)).thenReturn(holdResult(false));
        when(service.confirm(100L)).thenReturn(holdResult(false));

        mvc.perform(post("/api/stocks/release").contentType(MediaType.APPLICATION_JSON).content("{\"reservationId\":100}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/stocks/confirm").contentType(MediaType.APPLICATION_JSON).content("{\"reservationId\":100}"))
                .andExpect(status().isOk());
    }

    @Test
    void releasingAnAlreadyPickedUpReservationIsA409() throws Exception {
        when(service.release(100L)).thenThrow(new StockErrors.InvalidOperation("déjà retirée"));

        mvc.perform(post("/api/stocks/release").contentType(MediaType.APPLICATION_JSON).content("{\"reservationId\":100}"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateReturnsTheNewStock() throws Exception {
        when(service.updateStock(anyLong(), anyLong(), anyInt(), any())).thenReturn(item(12, 0));

        mvc.perform(put("/api/stocks/1/10").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(12))
                .andExpect(jsonPath("$.available").value(12));
    }

    @Test
    void updateWithANegativeQuantityIsABadRequest() throws Exception {
        mvc.perform(put("/api/stocks/1/10").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.quantity").exists());
    }

    @Test
    void deletingAnEligibleItemReturns204() throws Exception {
        doNothing().when(service).deleteStock(7L);

        mvc.perform(delete("/api/stocks/7"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingAnItemWithHistoryReturns409() throws Exception {
        doThrow(new StockErrors.InvalidOperation("historique à préserver"))
                .when(service).deleteStock(7L);

        mvc.perform(delete("/api/stocks/7"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateWhenADependencyIsDownIsA503() throws Exception {
        when(service.updateStock(anyLong(), anyLong(), anyInt(), any()))
                .thenThrow(new StockErrors.DependencyUnavailable("pharmacy-service", new RuntimeException("down")));

        mvc.perform(put("/api/stocks/1/10").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":12}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("pharmacy-service")));
    }

    @Test
    void movementsOfAnUnknownItemAreA404() throws Exception {
        when(service.movements(7L, 50)).thenThrow(new StockErrors.StockNotFound(7L));

        mvc.perform(get("/api/stocks/7/movements"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anUnexpectedFailureNeverLeaksInternals() throws Exception {
        when(service.hold(any())).thenThrow(new IllegalStateException("secret internal detail"));

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(VALID_HOLD))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Erreur interne du serveur"));
    }
}
