package tn.esprit.pharmap.prescription.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors;
import tn.esprit.pharmap.prescription.service.PrescriptionInsightsService;
import tn.esprit.pharmap.prescription.service.PrescriptionService;
import tn.esprit.pharmap.prescription.web.error.GlobalExceptionHandler;

import java.time.Instant;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrat HTTP de l'API : codes de statut et format JSON, sans base de données. */
class PrescriptionControllerTest {

    private PrescriptionService service;
    private MockMvc mvc;

    private static final String BODY = """
            {"pharmacyId":1,"doctorName":"Dr. Ben Salah","issueDate":"2026-12-08","expiryDate":"2027-01-08",
             "lines":[{"drugId":10,"quantity":2,"posology":"matin et soir"}]}""";

    @BeforeEach
    void setUp() {
        service = mock(PrescriptionService.class);
        PrescriptionInsightsService insights = mock(PrescriptionInsightsService.class);
        mvc = MockMvcBuilders.standaloneSetup(new PrescriptionController(service, insights))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static Prescription sample() {
        Prescription p = new Prescription("patient-1", 1L, "Dr. Ben Salah", LocalDate.of(2026, 12, 8),
                LocalDate.of(2027, 1, 8), Instant.parse("2026-12-10T09:00:00Z"));
        p.setId(5L);
        p.addLine(new PrescriptionLine(10, "Augmentin 1 g", 2, "matin et soir"));
        return p;
    }

    @Test
    void depositReturns201WithLocation() throws Exception {
        when(service.deposit(any())).thenReturn(sample());

        mvc.perform(post("/api/prescriptions").header("X-Patient-Id", "patient-1")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/prescriptions/5")))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.lines[0].remainingQuantity").value(2));
    }

    @Test
    void depositWithoutLinesIs400() throws Exception {
        mvc.perform(post("/api/prescriptions").header("X-Patient-Id", "patient-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pharmacyId\":1,\"doctorName\":\"Dr\",\"issueDate\":\"2026-12-08\",\"expiryDate\":\"2027-01-08\",\"lines\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.lines").exists());
    }

    @Test
    void depositWhenCatalogIsDownIs503() throws Exception {
        when(service.deposit(any())).thenThrow(new PrescriptionErrors.DependencyUnavailable("drug-catalog-service", null));

        mvc.perform(post("/api/prescriptions").header("X-Patient-Id", "patient-1")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("drug-catalog-service")));
    }

    @Test
    void unknownPrescriptionIs404() throws Exception {
        when(service.getFor(eq(99L), any())).thenThrow(new PrescriptionErrors.PrescriptionNotFound(99));
        mvc.perform(get("/api/prescriptions/99")).andExpect(status().isNotFound());
    }

    @Test
    void validatingANonPendingPrescriptionIs409() throws Exception {
        when(service.validate(5L)).thenThrow(new PrescriptionErrors.InvalidTransition("déjà validée", "VALIDATED"));
        mvc.perform(patch("/api/prescriptions/5/validate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.currentStatus").value("VALIDATED"));
    }

    @Test
    void rejectWithoutReasonIs400() throws Exception {
        mvc.perform(patch("/api/prescriptions/5/reject").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void coversAnswersABoolean() throws Exception {
        when(service.coverage(5L, 10L)).thenReturn(new PrescriptionService.Coverage(5L, 10L, true, 2, null));
        mvc.perform(get("/api/prescriptions/5/covers").param("drugId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));
    }

    @Test
    void myPrescriptionsRequireThePatientHeader() throws Exception {
        when(service.mine(any(String.class))).thenReturn(java.util.List.of(sample()));
        mvc.perform(get("/api/prescriptions/me")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/prescriptions/me").header("X-Patient-Id", "patient-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5));
    }
}
