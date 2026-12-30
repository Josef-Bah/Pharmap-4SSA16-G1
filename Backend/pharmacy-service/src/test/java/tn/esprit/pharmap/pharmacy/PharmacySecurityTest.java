package tn.esprit.pharmap.pharmacy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tn.esprit.pharmap.pharmacy.model.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;
import tn.esprit.pharmap.pharmacy.security.TokenRelayPostProcessor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may do what. Requests carry a real {@code Authorization} header with Keycloak-shaped claims, so the
 * whole chain runs (role conversion included); only the signature check of the decoder is replaced.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pharmacysecurity;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PharmacySecurityTest {

    private static final String DUTY = "{\"startDate\":\"2030-01-01\",\"endDate\":\"2030-01-07\"}";

    @Autowired MockMvc mvc;
    @Autowired PharmacyRepository repository;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean RabbitTemplate rabbitTemplate;

    private long own;
    private long other;

    @BeforeEach
    void data() {
        repository.deleteAll();
        own = save("OWN");
        other = save("OTHER");
        when(decoder.decode("patient")).thenReturn(token("patient", Map.of("realm_access", Map.of("roles", List.of("PATIENT")))));
        when(decoder.decode("admin")).thenReturn(token("admin", Map.of("realm_access", Map.of("roles", List.of("ADMIN")))));
        when(decoder.decode("pharmacist")).thenReturn(token("pharmacist",
                Map.of("realm_access", Map.of("roles", List.of("PHARMACIST")), "pharmacyId", own)));
        when(decoder.decode("unassigned")).thenReturn(token("unassigned",
                Map.of("realm_access", Map.of("roles", List.of("PHARMACIST")))));
        when(decoder.decode("roleless")).thenReturn(token("roleless", Map.of("scope", "openid")));
        when(decoder.decode("forged")).thenThrow(new BadJwtException("The iss claim is not valid"));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private long save(String license) {
        Pharmacy p = new Pharmacy();
        p.setName(license);
        p.setAddress("1 Rue Test");
        p.setCity("Tunis");
        p.setLatitude(36.8);
        p.setLongitude(10.18);
        p.setLicenseNumber(license);
        p.setPharmacistKeycloakId("kc-" + license);
        return repository.save(p).getId();
    }

    private static Jwt token(String value, Map<String, Object> claims) {
        return new Jwt(value, Instant.now(), Instant.now().plusSeconds(300), Map.of("alg", "RS256"), claims);
    }

    private static String pharmacy(String license, String extra) {
        return """
                {"name":"N","address":"1 Rue","city":"Tunis","latitude":36.8,"longitude":10.18,"licenseNumber":"%s"%s}
                """.formatted(license, extra);
    }

    private ResultActions as(String token, MockHttpServletRequestBuilder request, String body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void readingIsPublicButHidesThePharmacist() throws Exception {
        mvc.perform(get("/api/pharmacies")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pharmacistKeycloakId").doesNotExist());
        mvc.perform(get("/api/pharmacies/" + own)).andExpect(status().isOk())
                .andExpect(jsonPath("$.pharmacistKeycloakId").doesNotExist());
        as("admin", get("/api/pharmacies/" + own), "").andExpect(jsonPath("$.pharmacistKeycloakId").value("kc-OWN"));
    }

    @Test
    void writingWithoutTokenIs401InTheCommonErrorFormat() throws Exception {
        as(null, post("/api/pharmacies"), pharmacy("X", ""))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/pharmacies"));
        as(null, delete("/api/pharmacies/" + own), "").andExpect(status().isUnauthorized());
        as(null, post("/api/pharmacies/" + own + "/duties"), DUTY).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidTokenIs401EvenOnAPublicEndpoint() throws Exception {
        as("forged", get("/api/pharmacies"), "").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void patientAndRolelessUserCannotWrite() throws Exception {
        for (String token : List.of("patient", "roleless")) {
            as(token, post("/api/pharmacies"), pharmacy("X", "")).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            as(token, put("/api/pharmacies/" + own), pharmacy("OWN", "")).andExpect(status().isForbidden());
            as(token, post("/api/pharmacies/" + own + "/duties"), DUTY).andExpect(status().isForbidden());
            as(token, delete("/api/pharmacies/" + own), "").andExpect(status().isForbidden());
        }
    }

    @Test
    void pharmacistManagesOnlyTheirOwnPharmacy() throws Exception {
        String hours = "{\"openingHours\":[]}";
        as("pharmacist", put("/api/pharmacies/" + own), pharmacy("OWN", "")).andExpect(status().isOk());
        as("pharmacist", put("/api/pharmacies/" + own + "/opening-hours"), hours).andExpect(status().isOk());
        String duty = as("pharmacist", post("/api/pharmacies/" + own + "/duties"), DUTY)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String dutyId = duty.replaceAll("(?s).*?\"id\":(\\d+).*", "$1");
        as("pharmacist", delete("/api/pharmacies/" + own + "/duties/" + dutyId), "").andExpect(status().isNoContent());

        as("pharmacist", put("/api/pharmacies/" + other), pharmacy("OTHER", "")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("own pharmacy")));
        as("pharmacist", put("/api/pharmacies/" + other + "/opening-hours"), hours).andExpect(status().isForbidden());
        as("pharmacist", post("/api/pharmacies/" + other + "/duties"), DUTY).andExpect(status().isForbidden());
        as("pharmacist", delete("/api/pharmacies/" + other + "/duties/1"), "").andExpect(status().isForbidden());
        as("unassigned", put("/api/pharmacies/" + own), pharmacy("OWN", "")).andExpect(status().isForbidden());
    }

    @Test
    void pharmacistCannotCreateDeleteOrReassign() throws Exception {
        as("pharmacist", post("/api/pharmacies"), pharmacy("X", "")).andExpect(status().isForbidden());
        as("pharmacist", delete("/api/pharmacies/" + own), "").andExpect(status().isForbidden());
        as("pharmacist", put("/api/pharmacies/" + own), pharmacy("OWN", ",\"pharmacistKeycloakId\":\"me\""))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("administrator")));
        assertThat(repository.findById(own).orElseThrow().getPharmacistKeycloakId()).isEqualTo("kc-OWN");
    }

    @Test
    void adminCanDoEverything() throws Exception {
        as("admin", post("/api/pharmacies"), pharmacy("NEW", "")).andExpect(status().isCreated());
        as("admin", put("/api/pharmacies/" + other), pharmacy("OTHER", ",\"pharmacistKeycloakId\":\"kc-2\""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pharmacistKeycloakId").value("kc-2"));
        as("admin", post("/api/pharmacies/" + other + "/duties"), DUTY).andExpect(status().isCreated());
        as("admin", delete("/api/pharmacies/" + own), "").andExpect(status().isNoContent());
    }

    @Test
    void messagesCarryTheCallersToken() {
        TokenRelayPostProcessor relay = new TokenRelayPostProcessor();
        assertThat(relay.postProcessMessage(message()).getMessageProperties().getHeaders()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(token("abc", Map.of("sub", "u1")), List.of()));
        String header = relay.postProcessMessage(message()).getMessageProperties().getHeader("Authorization");
        assertThat(header).isEqualTo("Bearer abc");
    }

    private static Message message() {
        return new Message("{}".getBytes(), new MessageProperties());
    }
}
