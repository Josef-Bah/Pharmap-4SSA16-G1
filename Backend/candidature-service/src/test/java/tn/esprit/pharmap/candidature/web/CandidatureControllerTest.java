package tn.esprit.pharmap.candidature.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.pharmap.candidature.domain.Application;
import tn.esprit.pharmap.candidature.domain.ApplicationStatus;
import tn.esprit.pharmap.candidature.service.CandidatErrors;
import tn.esprit.pharmap.candidature.service.CandidatureService;
import tn.esprit.pharmap.candidature.web.error.GlobalExceptionHandler;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationUpdateRequest;
import tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.DecisionRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrat HTTP de l'API candidature : codes de statut et format JSON, sans base de données. */
class CandidatureControllerTest {

    private CandidatureService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(CandidatureService.class);
        mvc = MockMvcBuilders.standaloneSetup(new CandidatureController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static Application pending() {
        Application a = new Application(1L, 10L, "Je suis motivé", LocalDate.parse("2026-11-11"),
                Instant.parse("2026-11-11T10:00:00Z"));
        a.setId(7L);
        a.setStatus(ApplicationStatus.PENDING);
        return a;
    }

    private static final String VALID_APPLY =
            "{\"candidateId\":1,\"jobId\":10,\"motivation\":\"Je suis motivé\"}";

    private static final String VALID_ACCEPT =
            "{\"decision\":\"ACCEPTED\"}";

    // ------------------------------------------------------------------ GET

    @Test
    void listFiltersByCandidate() throws Exception {
        when(service.findByFilters(eq(1L), eq(null), eq(null))).thenReturn(List.of(pending()));

        mvc.perform(get("/mic3/candidature/applications").param("candidateId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].candidateId").value(1))
                .andExpect(jsonPath("$[0].jobId").value(10))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void getReturnsTheCandidature() throws Exception {
        when(service.findDetailedById(7L)).thenReturn(tn.esprit.pharmap.candidature.web.dto.CandidatureDtos.ApplicationResponse.from(pending()));

        mvc.perform(get("/mic3/candidature/applications/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getOfAnUnknownCandidatureIsA404() throws Exception {
        when(service.findDetailedById(7L)).thenThrow(new CandidatErrors.CandidatureNotFound(7L));

        mvc.perform(get("/mic3/candidature/applications/7"))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ POST

    @Test
    void applyCreatesACandidatureWith201() throws Exception {
        Application created = pending();
        created.setId(7L);
        created.setStatus(ApplicationStatus.PENDING);
        when(service.apply(any())).thenReturn(created);

        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_APPLY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.candidateId").value(1))
                .andExpect(jsonPath("$.jobId").value(10))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void applyWithUnknownCandidateIsA404() throws Exception {
        when(service.apply(any())).thenThrow(new CandidatErrors.CandidatNotFound(1L));

        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_APPLY))
                .andExpect(status().isNotFound());
    }

    @Test
    void applyWithUnknownJobIsA404() throws Exception {
        when(service.apply(any())).thenThrow(new CandidatErrors.JobNotFound(10L));

        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_APPLY))
                .andExpect(status().isNotFound());
    }

    @Test
    void applyDuplicateIsA409() throws Exception {
        when(service.apply(any())).thenThrow(new CandidatErrors.DuplicateApplication(1L, 10L));

        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_APPLY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details.candidatId").value(1))
                .andExpect(jsonPath("$.details.jobId").value(10));
    }

    @Test
    void applyWithMissingCandidateIdIsA400() throws Exception {
        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":10,\"motivation\":\"Je suis motivé\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.candidateId").exists());
    }

    @Test
    void applyWithFutureDateIsA400() throws Exception {
        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":10,\"motivation\":\"Je suis motivé\","
                                + "\"applicationDate\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void applyWithoutMotivationIsA400() throws Exception {
        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.motivation").exists());
    }

    @Test
    void applyWithMotivationOverDatabaseLimitIsA400() throws Exception {
        String motivation = "x".repeat(2001);
        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":10,\"motivation\":\"" + motivation + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateChangesMotivationAndDate() throws Exception {
        Application updated = pending();
        updated.setMotivation("Nouvelle motivation");
        updated.setApplicationDate(LocalDate.parse("2026-11-12"));
        when(service.update(eq(7L), any(ApplicationUpdateRequest.class))).thenReturn(updated);

        mvc.perform(put("/mic3/candidature/applications/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivation\":\"Nouvelle motivation\",\"applicationDate\":\"2026-11-12\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motivation").value("Nouvelle motivation"))
                .andExpect(jsonPath("$.applicationDate").value("2026-11-12"));
    }

    @Test
    void applyWithMalformedJsonIsA400() throws Exception {
        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ PUT decision

    @Test
    void acceptSetsStatusAccepted() throws Exception {
        Application decided = pending();
        decided.setStatus(ApplicationStatus.ACCEPTED);
        decided.setDecidedAt(Instant.parse("2026-11-12T09:00:00Z"));
        when(service.decide(eq(7L), any())).thenReturn(decided);

        mvc.perform(put("/mic3/candidature/applications/7/decision")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ACCEPT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.decidedAt").value("2026-11-12T09:00:00Z"));
    }

    @Test
    void rejectSetsStatusRejected() throws Exception {
        Application decided = pending();
        decided.setStatus(ApplicationStatus.REJECTED);
        decided.setDecidedAt(Instant.parse("2026-11-12T09:00:00Z"));
        when(service.decide(eq(7L), any())).thenReturn(decided);

        mvc.perform(put("/mic3/candidature/applications/7/decision")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void decidingAnAlreadyProcessedCandidatureIsA409() throws Exception {
        when(service.decide(eq(7L), any()))
                .thenThrow(new CandidatErrors.AlreadyProcessed(7L, "ACCEPTED"));

        mvc.perform(put("/mic3/candidature/applications/7/decision")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ACCEPT))
                .andExpect(status().isConflict());
    }

    @Test
    void decidingWithPENDINGIsA400() throws Exception {
        when(service.decide(eq(7L), any())).thenThrow(new CandidatErrors.InvalidDecision("PENDING interdit"));
        mvc.perform(put("/mic3/candidature/applications/7/decision")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"PENDING\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void decidingWithAnUnknownDecisionValueIsA400() throws Exception {
        mvc.perform(put("/mic3/candidature/applications/7/decision")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void deletingAPendingCandidatureReturns204() throws Exception {
        doNothing().when(service).delete(7L);

        mvc.perform(delete("/mic3/candidature/applications/7"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingAnAlreadyProcessedCandidatureIsA409() throws Exception {
        doThrow(new CandidatErrors.AlreadyProcessed(7L, "REJECTED")).when(service).delete(7L);

        mvc.perform(delete("/mic3/candidature/applications/7"))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ global errors

    @Test
    void anUnexpectedFailureNeverLeaksInternals() throws Exception {
        when(service.apply(any())).thenThrow(new IllegalStateException("secret internal detail"));

        mvc.perform(post("/mic3/candidature/applications")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_APPLY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Erreur interne du serveur"));
    }
}
