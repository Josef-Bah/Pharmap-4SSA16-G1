package tn.esprit.pharmap.pharmacy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tn.esprit.pharmap.pharmacy.event.DutyChangedEvent;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the REST contract on H2, with RabbitMQ mocked. Access rights are covered by PharmacySecurityTest. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class PharmacyApiTest {

    @Autowired MockMvc mvc;
    @Autowired PharmacyRepository repository;
    @Autowired MessageConverter messageConverter;
    @MockitoBean RabbitTemplate rabbitTemplate;

    @BeforeEach
    void clean() {
        repository.deleteAll();
        reset(rabbitTemplate);
    }

    // ------------------------------------------------------------------ helpers

    private static String pharmacyJson(String name, String city, double lat, double lng, String license) {
        return """
                {"name":"%s","address":"1 Rue Test","city":"%s","latitude":%s,"longitude":%s,
                 "phone":"71 123 456","licenseNumber":"%s"}
                """.formatted(name, city, lat, lng, license);
    }

    private ResultActions json(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void actuatorExposesHealthInfoAndMetrics() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("pharmacy-service"));

        mvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());
    }

    @Test
    void everyResponseNamesTheInstanceThatAnswered() throws Exception {
        mvc.perform(get("/api/pharmacies"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Served-By", "pharmacy-test"));
    }

    /** Creates a pharmacy through the API and returns its id. */
    private long create(String name, String city, double lat, double lng, String license) throws Exception {
        String response = json(post("/api/pharmacies"), pharmacyJson(name, city, lat, lng, license))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(response.replaceAll("(?s).*\"id\":(\\d+).*", "$1"));
    }

    // ------------------------------------------------------------------- create

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        json(post("/api/pharmacies"), pharmacyJson("Pharmacie A", "Tunis", 36.8, 10.18, "LIC-1"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/pharmacies/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Pharmacie A"))
                .andExpect(jsonPath("$.licenseNumber").value("LIC-1"))
                .andExpect(jsonPath("$.distanceKm").doesNotExist());
    }

    @Test
    void createWithInvalidBodyReturns400ListingTheFields() throws Exception {
        json(post("/api/pharmacies"), """
                {"name":"","address":"x","city":"Tunis","latitude":123,"longitude":10,"licenseNumber":"L"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/pharmacies"))
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.message", containsString("name")))
                .andExpect(jsonPath("$.message", containsString("latitude")));
    }

    @Test
    void createWithMalformedJsonReturns400() throws Exception {
        json(post("/api/pharmacies"), "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createWithDuplicateLicenseReturns409EvenWithDifferentCase() throws Exception {
        create("A", "Tunis", 36.8, 10.18, "LIC-DUP");
        json(post("/api/pharmacies"), pharmacyJson("B", "Sfax", 34.7, 10.7, "lic-dup"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message", containsString("lic-dup")));
    }

    // --------------------------------------------------------------- read / list

    @Test
    void getUnknownPharmacyReturns404InCommonErrorFormat() throws Exception {
        mvc.perform(get("/api/pharmacies/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString("9999")))
                .andExpect(jsonPath("$.path").value("/api/pharmacies/9999"));
    }

    @Test
    void getWithNonNumericIdReturns400() throws Exception {
        mvc.perform(get("/api/pharmacies/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void listFiltersByCityIgnoringCaseAndSortsByName() throws Exception {
        create("Zeta", "Tunis", 36.8, 10.18, "L1");
        create("Alpha", "Tunis", 36.81, 10.19, "L2");
        create("Beta", "Sfax", 34.74, 10.76, "L3");

        mvc.perform(get("/api/pharmacies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].name").value("Alpha"));

        mvc.perform(get("/api/pharmacies").param("city", "tUNIS"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[1].name").value("Zeta"));

        mvc.perform(get("/api/pharmacies").param("city", "Nowhere"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ------------------------------------------------------------------- update

    @Test
    void updateChangesFieldsAndKeepsPharmacistWhenOmitted() throws Exception {
        String body = """
                {"name":"A","address":"1 Rue","city":"Tunis","latitude":36.8,"longitude":10.18,
                 "licenseNumber":"LIC-U","pharmacistKeycloakId":"kc-123"}
                """;
        String created = json(post("/api/pharmacies"), body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(created.replaceAll("(?s).*\"id\":(\\d+).*", "$1"));

        json(put("/api/pharmacies/" + id), pharmacyJson("A renamed", "Ariana", 36.86, 10.19, "LIC-U"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("A renamed"))
                .andExpect(jsonPath("$.city").value("Ariana"))
                .andExpect(jsonPath("$.pharmacistKeycloakId").value("kc-123"));
    }

    @Test
    void updateUnknownReturns404AndInvalidReturns400() throws Exception {
        json(put("/api/pharmacies/9999"), pharmacyJson("A", "Tunis", 36.8, 10.18, "L")).andExpect(status().isNotFound());
        long id = create("A", "Tunis", 36.8, 10.18, "L-OK");
        json(put("/api/pharmacies/" + id), pharmacyJson("", "Tunis", 36.8, 10.18, "L-OK")).andExpect(status().isBadRequest());
    }

    @Test
    void updateCannotStealAnotherPharmacysLicense() throws Exception {
        create("A", "Tunis", 36.8, 10.18, "LIC-A");
        long b = create("B", "Tunis", 36.9, 10.2, "LIC-B");
        json(put("/api/pharmacies/" + b), pharmacyJson("B", "Tunis", 36.9, 10.2, "LIC-A"))
                .andExpect(status().isConflict());
        // keeping its own license is fine
        json(put("/api/pharmacies/" + b), pharmacyJson("B2", "Tunis", 36.9, 10.2, "LIC-B"))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------- delete

    @Test
    void deleteRemovesPharmacyWithItsHoursAndDuties() throws Exception {
        long id = create("A", "Tunis", 36.8, 10.18, "L-DEL");
        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2030-01-01","endDate":"2030-01-07"}""").andExpect(status().isCreated());
        json(put("/api/pharmacies/" + id + "/opening-hours"), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"08:00","closeTime":"18:00"}]}""")
                .andExpect(status().isOk());

        mvc.perform(delete("/api/pharmacies/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/pharmacies/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/pharmacies/" + id)).andExpect(status().isNotFound());
        assertThat(repository.count()).isZero();
    }

    // ------------------------------------------------------------------- nearby

    @Test
    void nearbyReturnsOnlyPharmaciesInRadiusSortedByDistance() throws Exception {
        create("Far (Sfax)", "Sfax", 34.7406, 10.7603, "N1");
        create("Close", "Tunis", 36.8100, 10.1850, "N2");   // ~0.5 km from the point
        create("Mid", "Tunis", 36.8400, 10.2200, "N3");     // ~5 km from the point

        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36.8065").param("lng", "10.1815").param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Close"))
                .andExpect(jsonPath("$[1].name").value("Mid"))
                .andExpect(jsonPath("$[0].distanceKm").isNumber())
                .andExpect(jsonPath("$[0].distanceKm").value(org.hamcrest.Matchers.lessThan(1.0)));

        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36.8065").param("lng", "10.1815").param("radius", "1"))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void nearbyUsesFiveKmWhenRadiusIsOmitted() throws Exception {
        create("Close", "Tunis", 36.8100, 10.1850, "D1");
        create("Ten km away", "Tunis", 36.8965, 10.1815, "D2");
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36.8065").param("lng", "10.1815"))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void nearbyRejectsBadParameters() throws Exception {
        mvc.perform(get("/api/pharmacies/nearby").param("lng", "10")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "abc").param("lng", "10")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "95").param("lng", "10")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36").param("lng", "200")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36").param("lng", "10").param("radius", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/pharmacies/nearby").param("lat", "36").param("lng", "10").param("radius", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("radius")));
    }

    // ------------------------------------------------------------------ on-duty

    @Test
    void onDutyUsesInclusiveBoundsAndDistinctResults() throws Exception {
        long a = create("Alpha", "Tunis", 36.8, 10.18, "G1");
        long b = create("Beta", "Tunis", 36.9, 10.2, "G2");
        // Alpha has two overlapping periods covering the same day: it must still appear once
        json(post("/api/pharmacies/" + a + "/duties"), """
                {"startDate":"2030-03-01","endDate":"2030-03-07"}""").andExpect(status().isCreated());
        json(post("/api/pharmacies/" + a + "/duties"), """
                {"startDate":"2030-03-05","endDate":"2030-03-10"}""").andExpect(status().isCreated());
        json(post("/api/pharmacies/" + b + "/duties"), """
                {"startDate":"2030-03-08","endDate":"2030-03-14"}""").andExpect(status().isCreated());

        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-03-01"))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].name").value("Alpha"));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-03-06"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-03-09"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-03-14"))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].name").value("Beta"));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-03-15"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void onDutyDefaultsToTodayAndRejectsMalformedDate() throws Exception {
        long a = create("Alpha", "Tunis", 36.8, 10.18, "T1");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Africa/Tunis"));
        json(post("/api/pharmacies/" + a + "/duties"),
                "{\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(today.minusDays(1), today.plusDays(1)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/pharmacies/on-duty")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "01/03/2030")).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------- duties

    @Test
    void addDutyReturns201AndPublishesAnEvent() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "E1");

        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2030-05-01","endDate":"2030-05-07"}""")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/pharmacies/" + id + "/duties/")))
                .andExpect(jsonPath("$.pharmacyId").value(id))
                .andExpect(jsonPath("$.startDate").value("2030-05-01"));

        org.mockito.ArgumentCaptor<DutyChangedEvent> captor = org.mockito.ArgumentCaptor.forClass(DutyChangedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("pharmap.events"), eq("pharmacy.duty.changed"), captor.capture());
        DutyChangedEvent event = captor.getValue();
        assertThat(event.action()).isEqualTo(DutyChangedEvent.Action.ADDED);
        assertThat(event.pharmacyId()).isEqualTo(id);
        assertThat(event.pharmacyName()).isEqualTo("Alpha");
        assertThat(event.city()).isEqualTo("Tunis");
        assertThat(event.startDate()).isEqualTo(LocalDate.of(2030, 5, 1));
        assertThat(event.endDate()).isEqualTo(LocalDate.of(2030, 5, 7));
    }

    @Test
    void addDutyValidation() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "E2");
        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2030-05-10","endDate":"2030-05-01"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("endDate")));
        json(post("/api/pharmacies/" + id + "/duties"), "{\"startDate\":\"2030-05-10\"}")
                .andExpect(status().isBadRequest());
        json(post("/api/pharmacies/" + id + "/duties"), "{\"startDate\":\"nope\",\"endDate\":\"2030-05-10\"}")
                .andExpect(status().isBadRequest());
        json(post("/api/pharmacies/9999/duties"), """
                {"startDate":"2030-05-01","endDate":"2030-05-07"}""").andExpect(status().isNotFound());
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    void dutySucceedsEvenWhenTheBrokerIsDown() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "E3");
        doThrow(new AmqpConnectException(new IOException("connection refused")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));

        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2030-06-01","endDate":"2030-06-07"}""")
                .andExpect(status().isCreated());

        mvc.perform(get("/api/pharmacies/" + id + "/duties")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void listAndRemoveDuties() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "E4");
        long other = create("Beta", "Tunis", 36.9, 10.2, "E5");
        String created = json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2030-07-01","endDate":"2030-07-07"}""").andReturn().getResponse().getContentAsString();
        long dutyId = Long.parseLong(created.replaceAll("(?s).*\"id\":(\\d+).*", "$1"));
        reset(rabbitTemplate);

        mvc.perform(get("/api/pharmacies/" + id + "/duties"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(dutyId));

        // a duty cannot be removed through another pharmacy
        mvc.perform(delete("/api/pharmacies/" + other + "/duties/" + dutyId)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/pharmacies/" + id + "/duties/" + dutyId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/pharmacies/" + id + "/duties")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/pharmacies/on-duty").param("date", "2030-07-03")).andExpect(jsonPath("$", hasSize(0)));

        org.mockito.ArgumentCaptor<DutyChangedEvent> captor = org.mockito.ArgumentCaptor.forClass(DutyChangedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("pharmap.events"), eq("pharmacy.duty.changed"), captor.capture());
        assertThat(captor.getValue().action()).isEqualTo(DutyChangedEvent.Action.REMOVED);
    }

    @Test
    void eventIsSerialisedAsPlainJsonForOtherServices() {
        DutyChangedEvent event = new DutyChangedEvent(DutyChangedEvent.Action.ADDED, 7L, "Pharmacie du Lac", "Tunis",
                LocalDate.of(2030, 5, 1), LocalDate.of(2030, 5, 7), Instant.parse("2030-04-30T10:15:30Z"));
        Message message = messageConverter.toMessage(event, new MessageProperties());
        String json = new String(message.getBody(), StandardCharsets.UTF_8);

        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(json).contains("\"action\":\"ADDED\"", "\"pharmacyId\":7", "\"pharmacyName\":\"Pharmacie du Lac\"",
                "\"city\":\"Tunis\"", "\"startDate\":\"2030-05-01\"", "\"endDate\":\"2030-05-07\"",
                "\"occurredAt\":\"2030-04-30T10:15:30Z\"");
    }

    // ------------------------------------------------------------ opening hours

    @Test
    void openingHoursCanBeReplacedAndAreReturnedInWeekOrder() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "H1");

        json(put("/api/pharmacies/" + id + "/opening-hours"), """
                {"openingHours":[
                  {"dayOfWeek":"WEDNESDAY","openTime":"14:00","closeTime":"19:00"},
                  {"dayOfWeek":"MONDAY","openTime":"08:30","closeTime":"19:30"},
                  {"dayOfWeek":"WEDNESDAY","openTime":"08:00","closeTime":"12:30"}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$[1].dayOfWeek").value("WEDNESDAY"))
                .andExpect(jsonPath("$[1].openTime", startsWith("08:00")))
                .andExpect(jsonPath("$[2].openTime", startsWith("14:00")));

        // replacing, not appending
        json(put("/api/pharmacies/" + id + "/opening-hours"), """
                {"openingHours":[{"dayOfWeek":"FRIDAY","openTime":"09:00","closeTime":"13:00"}]}""")
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/pharmacies/" + id + "/opening-hours"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].dayOfWeek").value("FRIDAY"));

        // empty list clears
        json(put("/api/pharmacies/" + id + "/opening-hours"), "{\"openingHours\":[]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void openingHoursValidation() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "H2");
        String url = "/api/pharmacies/" + id + "/opening-hours";

        json(put(url), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"18:00","closeTime":"08:00"}]}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("closeTime")));
        json(put(url), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"08:00","closeTime":"12:00"},
                                 {"dayOfWeek":"MONDAY","openTime":"11:00","closeTime":"15:00"}]}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("overlap")));
        json(put(url), """
                {"openingHours":[{"dayOfWeek":"FUNDAY","openTime":"08:00","closeTime":"12:00"}]}""")
                .andExpect(status().isBadRequest());
        json(put(url), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"08:00"}]}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("closeTime")));
        json(put(url), "{}").andExpect(status().isBadRequest());
        json(put("/api/pharmacies/9999/opening-hours"), "{\"openingHours\":[]}").andExpect(status().isNotFound());

        // touching slots are allowed (12:00 close, 12:00 open)
        json(put(url), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"08:00","closeTime":"12:00"},
                                 {"dayOfWeek":"MONDAY","openTime":"12:00","closeTime":"15:00"}]}""")
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------- detail

    @Test
    void detailIncludesHoursAndOnlyCurrentOrFutureDuties() throws Exception {
        long id = create("Alpha", "Tunis", 36.8, 10.18, "X1");
        json(put("/api/pharmacies/" + id + "/opening-hours"), """
                {"openingHours":[{"dayOfWeek":"MONDAY","openTime":"08:00","closeTime":"18:00"}]}""");
        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2020-01-01","endDate":"2020-01-07"}""");
        json(post("/api/pharmacies/" + id + "/duties"), """
                {"startDate":"2099-01-01","endDate":"2099-01-07"}""");

        mvc.perform(get("/api/pharmacies/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openingHours", hasSize(1)))
                .andExpect(jsonPath("$.upcomingDuties", hasSize(1)))
                .andExpect(jsonPath("$.upcomingDuties[0].startDate").value("2099-01-01"));

        // list view stays light: no associations in the payload
        mvc.perform(get("/api/pharmacies"))
                .andExpect(jsonPath("$[0].openingHours").doesNotExist())
                .andExpect(jsonPath("$[0].upcomingDuties").doesNotExist());
    }

    // -------------------------------------------------------------- misc errors

    @Test
    void unsupportedMethodAndUnknownPathUseTheCommonErrorFormat() throws Exception {
        mvc.perform(post("/api/pharmacies/1/opening-hours").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path", endsWith("/opening-hours")));
        mvc.perform(get("/api/unknown")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
    }
}
