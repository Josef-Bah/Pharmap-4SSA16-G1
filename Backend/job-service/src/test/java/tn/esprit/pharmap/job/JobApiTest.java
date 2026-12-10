package tn.esprit.pharmap.job;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.pharmap.job.messaging.JobNotificationPublisher;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.verify;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobApiTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JobNotificationPublisher notifications;

    @Test
    void jobEndpointReturnsTheContractExpectedByCandidature() throws Exception {
        MvcResult created = mvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Développeuse","description":"Offre de test",
                                 "available":true,"date":"2026-12-01"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn();

        verify(notifications).publishNewJob("Développeuse");

        mvc.perform(get(created.getResponse().getHeader("Location")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Développeuse"))
                .andExpect(jsonPath("$.date").value("2026-12-01"));
    }

    @Test
    void preservesUnavailableStatusInSuccessfulJobResponse() throws Exception {
        MvcResult created = mvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Fermée","description":"Offre close",
                                 "available":false,"date":"2026-12-01"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        mvc.perform(get(created.getResponse().getHeader("Location")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }
}
