package tn.esprit.pharmap.prescription.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.security.TestTokens;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors;
import tn.esprit.pharmap.prescription.service.PrescriptionInsightsService;
import tn.esprit.pharmap.prescription.service.PrescriptionService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrat HTTP de l'API, avec la vraie configuration de sécurité : statuts, format JSON et droits de chaque rôle. */
@SpringBootTest
@AutoConfigureMockMvc
class PrescriptionControllerTest {

    private static final RequestPostProcessor PATIENT = authentication(TestTokens.patient("patient-1"));
    private static final RequestPostProcessor OTHER_PATIENT = authentication(TestTokens.patient("patient-2"));
    private static final RequestPostProcessor PHARMACIST = authentication(TestTokens.pharmacist(1));
    private static final RequestPostProcessor OTHER_PHARMACIST = authentication(TestTokens.pharmacist(2));
    private static final RequestPostProcessor ADMIN = authentication(TestTokens.admin());

    private static final String BODY = """
            {"pharmacyId":1,"doctorName":"Dr. Ben Salah","issueDate":"2026-12-08","expiryDate":"2027-01-08",
             "lines":[{"drugId":10,"quantity":2,"posology":"matin et soir"}]}""";
    private static final String REASON = "{\"reason\":\"Signature absente\"}";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PrescriptionService service;
    @MockitoBean
    private PrescriptionInsightsService insights;

    /** L'ordonnance 5 appartient à patient-1 et est destinée à la pharmacie 1. */
    @BeforeEach
    void setUp() {
        Prescription p = new Prescription("patient-1", 1L, "Dr. Ben Salah", LocalDate.of(2026, 12, 8),
                LocalDate.of(2027, 1, 8), Instant.parse("2026-12-10T09:00:00Z"));
        p.setId(5L);
        p.addLine(new PrescriptionLine(10, "Augmentin 1 g", 2, "matin et soir"));
        when(service.get(5L)).thenReturn(p);
        when(service.deposit(any())).thenReturn(p);
        when(service.validate(5L)).thenReturn(p);
        when(service.reject(anyLong(), anyString())).thenReturn(p);
        when(service.mine("patient-1")).thenReturn(List.of(p));
    }

    private static MockHttpServletRequestBuilder deposit(String body) {
        return post("/api/prescriptions").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // ------------------------------------------------------------------ 401 : qui êtes-vous ?

    @Test
    void withoutTokenEverythingIs401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(deposit(BODY), get("/api/prescriptions/me"),
                get("/api/prescriptions/5"), get("/api/prescriptions/pharmacy/1"), patch("/api/prescriptions/5/validate"),
                delete("/api/prescriptions/5"), get("/api/prescriptions/5/covers").param("drugId", "10"))) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void theOldPatientHeaderNoLongerIdentifiesAnyone() throws Exception {
        mvc.perform(get("/api/prescriptions/me").header("X-Patient-Id", "patient-1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/prescriptions/5").header("X-Patient-Id", "patient-1").with(OTHER_PATIENT))
                .andExpect(status().isForbidden());
    }

    @Test
    void healthAndDocumentationStayPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.keycloak.scheme").value("bearer"));
        mvc.perform(get("/actuator/info")).andExpect(result ->
                org.assertj.core.api.Assertions.assertThat(result.getResponse().getStatus()).isNotIn(401, 403));
    }

    // ------------------------------------------------------------------ 403 : avez-vous le droit ?

    @Test
    void aPharmacistCannotDepositAndAPatientCannotDecide() throws Exception {
        mvc.perform(deposit(BODY).with(PHARMACIST)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("rôle")));
        mvc.perform(patch("/api/prescriptions/5/validate").with(PATIENT)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/prescriptions/5/reject").with(PATIENT)
                .contentType(MediaType.APPLICATION_JSON).content(REASON)).andExpect(status().isForbidden());
        mvc.perform(get("/api/prescriptions/pharmacy/1").with(PATIENT)).andExpect(status().isForbidden());
        verify(service, never()).deposit(any());
        verify(service, never()).validate(anyLong());
    }

    @Test
    void aPharmacistOnlyDecidesForTheirOwnPharmacy() throws Exception {
        mvc.perform(patch("/api/prescriptions/5/validate").with(OTHER_PHARMACIST)).andExpect(status().isForbidden());
        mvc.perform(get("/api/prescriptions/pharmacy/1").with(OTHER_PHARMACIST)).andExpect(status().isForbidden());
        verify(service, never()).validate(anyLong());

        mvc.perform(patch("/api/prescriptions/5/validate").with(PHARMACIST)).andExpect(status().isOk());
        mvc.perform(get("/api/prescriptions/pharmacy/1").with(PHARMACIST)).andExpect(status().isOk());
        mvc.perform(patch("/api/prescriptions/5/validate").with(ADMIN)).andExpect(status().isOk());
    }

    @Test
    void aPrescriptionIsReadableByItsPatientItsPharmacyAndAdmins() throws Exception {
        for (String path : List.of("", "/quote", "/generics", "/availability", "/coverage?drugId=10")) {
            String uri = "/api/prescriptions/5" + path;
            mvc.perform(get(uri).with(PATIENT)).andExpect(status().isOk());
            mvc.perform(get(uri).with(PHARMACIST)).andExpect(status().isOk());
            mvc.perform(get(uri).with(ADMIN)).andExpect(status().isOk());
            mvc.perform(get(uri).with(OTHER_PATIENT)).andExpect(status().isForbidden());
            mvc.perform(get(uri).with(OTHER_PHARMACIST)).andExpect(status().isForbidden());
        }
    }

    // ------------------------------------------------------------------ comportement métier inchangé

    @Test
    void thePatientOfADepositIsTheOneOfTheToken() throws Exception {
        mvc.perform(deposit(BODY).with(PATIENT))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/prescriptions/5")))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.lines[0].remainingQuantity").value(2));
        verify(service).deposit(argThat(c -> "patient-1".equals(c.patientKeycloakId())));
    }

    @Test
    void depositWithoutLinesIs400() throws Exception {
        mvc.perform(deposit("{\"pharmacyId\":1,\"doctorName\":\"Dr\",\"issueDate\":\"2026-12-08\",\"expiryDate\":\"2027-01-08\",\"lines\":[]}")
                        .with(PATIENT))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.lines").exists());
    }

    @Test
    void depositWhenCatalogIsDownIs503() throws Exception {
        when(service.deposit(any())).thenThrow(new PrescriptionErrors.DependencyUnavailable("drug-catalog-service", null));
        mvc.perform(deposit(BODY).with(PATIENT))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("drug-catalog-service")));
    }

    @Test
    void unknownPrescriptionIs404() throws Exception {
        when(service.get(99L)).thenThrow(new PrescriptionErrors.PrescriptionNotFound(99));
        mvc.perform(get("/api/prescriptions/99").with(PATIENT)).andExpect(status().isNotFound());
    }

    @Test
    void validatingANonPendingPrescriptionIs409() throws Exception {
        when(service.validate(5L)).thenThrow(new PrescriptionErrors.InvalidTransition("déjà validée", "VALIDATED"));
        mvc.perform(patch("/api/prescriptions/5/validate").with(PHARMACIST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.currentStatus").value("VALIDATED"));
    }

    @Test
    void rejectWithoutReasonIs400() throws Exception {
        mvc.perform(patch("/api/prescriptions/5/reject").with(PHARMACIST)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
    }

    @Test
    void coversAnswersABoolean() throws Exception {
        when(service.coverage(5L, 10L)).thenReturn(new PrescriptionService.Coverage(5L, 10L, true, 2, null));
        mvc.perform(get("/api/prescriptions/5/covers").param("drugId", "10").with(PATIENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));
    }

    @Test
    void myPrescriptionsAreThoseOfTheToken() throws Exception {
        mvc.perform(get("/api/prescriptions/me").with(PATIENT)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5));
        mvc.perform(get("/api/prescriptions/me").with(OTHER_PATIENT)).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void withdrawingUsesThePatientOfTheToken() throws Exception {
        mvc.perform(delete("/api/prescriptions/5").with(PATIENT)).andExpect(status().isNoContent());
        verify(service).withdraw(5L, "patient-1");
    }
}
