package tn.esprit.atelier3.candidature;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.atelier3.candidature.client.CandidatClient;
import tn.esprit.atelier3.candidature.client.CandidateDto;
import tn.esprit.atelier3.candidature.client.JobClient;
import tn.esprit.atelier3.candidature.client.JobDto;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;
import tn.esprit.atelier3.candidature.model.Application;
import tn.esprit.atelier3.candidature.model.ApplicationStatus;
import tn.esprit.atelier3.candidature.producer.ApplicationEventProducer;
import tn.esprit.atelier3.candidature.repository.ApplicationRepository;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationApiTest {

    private static final String API = "/mic3/candidature/applications";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationRepository repository;

    @MockBean
    private CandidatClient candidatClient;

    @MockBean
    private JobClient jobClient;

    @MockBean
    private ApplicationEventProducer eventProducer;

    @BeforeEach
    void clean() {
        repository.deleteAll();
        reset(candidatClient, jobClient, eventProducer);
    }

    @Test
    void createsAndEnrichesApplication() throws Exception {
        when(candidatClient.getCandidate(1L))
                .thenReturn(new CandidateDto(1L, "Amira", "Ben Salem", "amira@example.com", 8091));
        when(jobClient.getJob(1L))
                .thenReturn(new JobDto(1L, "Java Developer", "Spring Boot", true));

        String response = mvc.perform(post(API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":1,"jobId":1,"motivation":"I love Java"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString(API + "/")))
                .andExpect(jsonPath("$.candidateId").value(1))
                .andExpect(jsonPath("$.jobId").value(1))
                .andExpect(jsonPath("$.applicationDate").value(LocalDate.now().toString()))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(response.replaceAll("(?s).*\"id\":(\\d+).*", "$1"));
        verify(eventProducer).candidatureRecue("Nouvelle candidature #" + id
                + " reçue pour l'offre Java Developer (candidat #1).");

        mvc.perform(get(API + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidate.firstName").value("Amira"))
                .andExpect(jsonPath("$.job.title").value("Java Developer"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void rejectsDuplicateCandidateAndJobPairWith409() throws Exception {
        when(candidatClient.getCandidate(1L))
                .thenReturn(new CandidateDto(1L, "Amira", "Ben Salem", "amira@example.com", 8091));
        when(jobClient.getJob(1L)).thenReturn(new JobDto(1L, "Java Developer", "Spring Boot", true));
        String request = """
                {"candidateId":1,"jobId":1,"motivation":"I love Java"}
                """;

        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated());
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        verify(candidatClient).getCandidate(1L);
    }

    @Test
    void rejectsUnavailableJobWith409() throws Exception {
        when(candidatClient.getCandidate(1L))
                .thenReturn(new CandidateDto(1L, "Amira", "Ben Salem", "amira@example.com", 8091));
        when(jobClient.getJob(2L)).thenReturn(new JobDto(2L, "QA Engineer", "Testing", false));

        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":1,"jobId":2,"motivation":"Please consider me"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The job is not available"));
        org.assertj.core.api.Assertions.assertThat(repository.count()).isZero();
    }

    @Test
    void mapsMissingRemoteCandidateTo404() throws Exception {
        when(candidatClient.getCandidate(99L))
                .thenThrow(new RemoteResourceNotFoundException("Candidate not found"));

        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":99,"jobId":1,"motivation":"Please consider me"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        verify(jobClient, never()).getJob(1L);
    }

    @Test
    void mapsUnavailableJobServiceTo503() throws Exception {
        when(candidatClient.getCandidate(1L))
                .thenReturn(new CandidateDto(1L, "Amira", "Ben Salem", "amira@example.com", 8091));
        when(jobClient.getJob(1L))
                .thenThrow(new RemoteServiceUnavailableException("Job service is unavailable"));

        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":1,"jobId":1,"motivation":"Please consider me"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void rejectsFutureApplicationDateWith400() throws Exception {
        mvc.perform(post(API).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"candidateId":1,"jobId":1,"motivation":"Please consider me","applicationDate":"2999-01-01"}
                                """))
                .andExpect(status().isBadRequest());
        verify(candidatClient, never()).getCandidate(1L);
    }

    @Test
    void listsApplicationsUsingOptionalFilters() throws Exception {
        repository.save(new Application(1L, 1L, "first", LocalDate.now()));
        repository.save(new Application(1L, 2L, "second", LocalDate.now()));
        repository.save(new Application(2L, 1L, "third", LocalDate.now()));

        mvc.perform(get(API).param("candidateId", "1").param("jobId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].motivation").value("second"));
    }

    @Test
    void listsCandidateApplicationsAfterValidatingOnlyCandidate() throws Exception {
        when(candidatClient.getCandidate(1L))
                .thenReturn(new CandidateDto(1L, "Amira", "Ben Salem", "amira@example.com", 8091));
        repository.save(new Application(1L, 1L, "first", LocalDate.now()));

        mvc.perform(get(API + "/candidate/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        verify(candidatClient).getCandidate(1L);
        verify(jobClient, never()).getJob(1L);
    }

    @Test
    void listsJobApplicationsAfterValidatingOnlyJob() throws Exception {
        when(jobClient.getJob(1L)).thenReturn(new JobDto(1L, "Java Developer", "Spring Boot", true));
        repository.save(new Application(1L, 1L, "first", LocalDate.now()));

        mvc.perform(get(API + "/job/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].jobId").value(1));

        verify(jobClient).getJob(1L);
        verify(candidatClient, never()).getCandidate(1L);
    }

    @Test
    void decidesPendingApplicationAndPublishesDecision() throws Exception {
        Application saved = repository.save(new Application(1L, 2L, "motivation", LocalDate.now()));

        mvc.perform(patch(API + "/" + saved.getId() + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        verify(eventProducer).decisionRendue("Décision ACCEPTED pour la candidature #" + saved.getId()
                + " du candidat #1 (offre #2).");
    }

    @Test
    void rejectsDecisionForAlreadyDecidedApplication() throws Exception {
        Application application = new Application(1L, 2L, "motivation", LocalDate.now());
        application.setStatus(ApplicationStatus.ACCEPTED);
        Application saved = repository.save(application);

        mvc.perform(patch(API + "/" + saved.getId() + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isConflict());

        verify(eventProducer, never()).decisionRendue(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void updatesAndDeletesApplication() throws Exception {
        Application saved = repository.save(new Application(1L, 1L, "initial", LocalDate.now()));
        String path = API + "/" + saved.getId();

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivation":"updated","applicationDate":"%s"}
                                """.formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motivation").value("updated"));

        mvc.perform(delete(path)).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Test
    void returns404ForUnknownApplication() throws Exception {
        mvc.perform(get(API + "/9876"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
