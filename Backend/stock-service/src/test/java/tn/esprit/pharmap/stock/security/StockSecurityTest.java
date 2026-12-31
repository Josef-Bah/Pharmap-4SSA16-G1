package tn.esprit.pharmap.stock.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.repository.OutboxEventRepository;
import tn.esprit.pharmap.stock.repository.StockHoldRepository;
import tn.esprit.pharmap.stock.repository.StockItemRepository;
import tn.esprit.pharmap.stock.repository.StockMovementRepository;
import tn.esprit.pharmap.stock.service.StockService;

import java.time.Instant;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Droits de l'API : qui peut faire quoi, avec toute la chaîne de sécurité et des jetons de type Keycloak. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StockSecurityTest {

    @Autowired MockMvc mvc;
    @Autowired StockService stock;
    @Autowired StockItemRepository items;
    @Autowired StockHoldRepository holds;
    @Autowired StockMovementRepository movements;
    @Autowired OutboxEventRepository outbox;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void setUp() {
        outbox.deleteAll();
        holds.deleteAll();
        movements.deleteAll();
        items.deleteAll();
        when(decoder.decode("patient")).thenReturn(TestTokens.jwt("patient", null, "PATIENT"));
        when(decoder.decode("pharmacien")).thenReturn(TestTokens.jwt("pharmacien", 1L, "PHARMACIST"));
        when(decoder.decode("sansPharmacie")).thenReturn(TestTokens.jwt("sansPharmacie", null, "PHARMACIST"));
        when(decoder.decode("admin")).thenReturn(TestTokens.jwt("admin", null, "ADMIN"));
        when(decoder.decode("invalide")).thenThrow(new BadJwtException("signature invalide"));
    }

    private static MockHttpServletRequestBuilder as(String user, MockHttpServletRequestBuilder request) {
        return "-".equals(user) ? request : request.header("Authorization", "Bearer " + user);
    }

    @ParameterizedTest(name = "{0} {1} par {2} : {3}")
    @CsvSource({
            // Lecture publique
            "GET, /api/stocks?drugId=10,          -,             200",
            "GET, /api/stocks?drugId=10,          patient,       200",
            // Un jeton invalide est refusé même sur une route publique
            "GET, /api/stocks?drugId=10,          invalide,      401",
            // Stock d'une pharmacie : son pharmacien ou un administrateur
            "GET, /api/stocks/pharmacy/1,         -,             401",
            "GET, /api/stocks/pharmacy/1,         patient,       403",
            "GET, /api/stocks/pharmacy/1,         pharmacien,    200",
            "GET, /api/stocks/pharmacy/2,         pharmacien,    403",
            "GET, /api/stocks/pharmacy/1,         sansPharmacie, 403",
            "GET, /api/stocks/pharmacy/2,         admin,         200",
            "GET, /api/stocks/pharmacy/1/summary, patient,       403",
            "GET, /api/stocks/pharmacy/1/summary, pharmacien,    200",
            "GET, /api/stocks/pharmacy/2/summary, pharmacien,    403",
            // Un article inconnu reste une erreur 404 pour qui a le droit de demander
            "GET, /api/stocks/999/movements,      patient,       403",
            "GET, /api/stocks/999/movements,      pharmacien,    404",
    })
    void readingRights(String method, String uri, String user, int expected) throws Exception {
        mvc.perform(as(user, request(HttpMethod.valueOf(method), uri))).andExpect(status().is(expected));
    }

    @ParameterizedTest(name = "PUT /api/stocks/{0}/10 par {1} : {2}")
    @CsvSource({"1, -, 401", "1, invalide, 401", "1, patient, 403", "1, pharmacien, 200", "2, pharmacien, 403", "2, admin, 200"})
    void onlyThePharmacistOfThePharmacyOrAnAdminUpdatesStock(long pharmacyId, String user, int expected) throws Exception {
        mvc.perform(as(user, request(HttpMethod.PUT, "/api/stocks/{p}/10", pharmacyId))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":5}"))
                .andExpect(status().is(expected));
    }

    @ParameterizedTest(name = "DELETE par {0} : {1}")
    @CsvSource({"-, 401", "patient, 403", "pharmacien, 403", "admin, 204"})
    void onlyAnAdminDeletes(String user, int expected) throws Exception {
        StockItem item = items.save(new StockItem(1L, 10L, 5, Instant.now()));

        mvc.perform(as(user, request(HttpMethod.DELETE, "/api/stocks/{id}", item.getId())))
                .andExpect(status().is(expected));
    }

    @Test
    void aPatientHoldsUnitsButOnlyThePharmacyConfirmsThePickup() throws Exception {
        stock.updateStock(1, 10, 5, null);
        String hold = "{\"reservationId\":7,\"pharmacyId\":1,\"drugId\":10,\"quantity\":2}";
        String reservation = "{\"reservationId\":7}";

        mvc.perform(post("/api/stocks/hold").contentType(MediaType.APPLICATION_JSON).content(hold))
                .andExpect(status().isUnauthorized());
        mvc.perform(as("patient", post("/api/stocks/hold")).contentType(MediaType.APPLICATION_JSON).content(hold))
                .andExpect(status().isOk());
        mvc.perform(as("patient", post("/api/stocks/confirm")).contentType(MediaType.APPLICATION_JSON).content(reservation))
                .andExpect(status().isForbidden());
        mvc.perform(as("pharmacien", post("/api/stocks/confirm")).contentType(MediaType.APPLICATION_JSON).content(reservation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void theMovementsOfAnotherPharmacyAreHidden() throws Exception {
        long id = stock.updateStock(2, 10, 5, null).getId();

        mvc.perform(as("pharmacien", get("/api/stocks/{id}/movements", id))).andExpect(status().isForbidden());
        mvc.perform(as("admin", get("/api/stocks/{id}/movements", id))).andExpect(status().isOk());
    }

    @Test
    void refusalsUseTheSameErrorFormatAsTheRestOfTheApi() throws Exception {
        mvc.perform(get("/api/stocks/pharmacy/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/stocks/pharmacy/1"));
        // Refus de l'annotation @PreAuthorize du contrôleur
        mvc.perform(as("pharmacien", get("/api/stocks/pharmacy/2")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Votre compte n'a pas le droit d'effectuer cette action"));
    }
}
