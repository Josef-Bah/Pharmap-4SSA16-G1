package tn.esprit.pharmap.pharmacy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest
@AutoConfigureMockMvc
class PharmacyServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	void gatewaySmokeTestEndpointReturnsEmptyCollection() throws Exception {
		mockMvc.perform(get("/api/pharmacies").param("city", "Tunis"))
				.andExpect(status().isOk())
				.andExpect(content().json("[]"));
	}

	@Test
	void openApiUsesRelativeGatewayServerUrl() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"url\":\"/\"")));
	}

	@Test
	@Transactional
	void pharmacyCrudPersistsAndReturnsTheReferenceUsedByStock() throws Exception {
		MvcResult created = mockMvc.perform(post("/api/pharmacies")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Pharmacie Test","address":"Rue de Test","city":"Sousse",
								"latitude":35.82,"longitude":10.63,"phone":"12345678",
								"licenseNumber":"TEST-001","pharmacistKeycloakId":"pharmacist-test"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andReturn();
		String id = created.getResponse().getHeader("Location");
		id = id.substring(id.lastIndexOf('/') + 1);

		mockMvc.perform(get("/api/pharmacies/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Pharmacie Test"));

		mockMvc.perform(put("/api/pharmacies/{id}", id)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Pharmacie Modifiée","address":"Nouvelle rue","city":"Tunis",
								"latitude":36.80,"longitude":10.18,"phone":"87654321",
								"licenseNumber":"TEST-001","pharmacistKeycloakId":"pharmacist-test"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.city").value("Tunis"));

		mockMvc.perform(delete("/api/pharmacies/{id}", id))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/pharmacies/{id}", id))
				.andExpect(status().isNotFound());
	}
}
