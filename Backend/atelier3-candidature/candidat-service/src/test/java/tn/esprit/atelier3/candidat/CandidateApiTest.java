package tn.esprit.atelier3.candidat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void returnsCandidateById() throws Exception {
        mvc.perform(get("/mic1/candidates/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.firstName").value("Amira"))
                .andExpect(jsonPath("$.servicePort").value(8091));
    }

    @Test
    void returns404ForUnknownCandidate() throws Exception {
        mvc.perform(get("/mic1/candidates/999"))
                .andExpect(status().isNotFound());
    }
}
