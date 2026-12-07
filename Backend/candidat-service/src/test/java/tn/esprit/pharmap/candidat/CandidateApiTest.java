package tn.esprit.pharmap.candidat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void createsAndReturnsCandidateUsingCandidatureFeignContract() throws Exception {
        MvcResult created = mvc.perform(post("/mic1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstname":"Ada","lastname":"Lovelace","email":"ada@example.test",
                                 "address":{"street":"1 rue","city":"Tunis","postalCode":"1000","country":"TN"}}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.address.city").value("Tunis"))
                .andReturn();

        mvc.perform(get(created.getResponse().getHeader("Location")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Ada"))
                .andExpect(jsonPath("$.address.postalCode").value("1000"));
    }

    @Test
    void returnsNotFoundForUnknownCandidate() throws Exception {
        mvc.perform(get("/mic1/candidates/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateEmailAddresses() throws Exception {
        String request = """
                {"firstname":"Ada","lastname":"Lovelace","email":"duplicate@example.test",
                 "address":{"street":"1 rue","city":"Tunis","postalCode":"1000","country":"TN"}}
                """;

        mvc.perform(post("/mic1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mvc.perform(post("/mic1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());
    }
}
