package tn.esprit.pharmap.drugcatalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest
@AutoConfigureMockMvc
class DrugCatalogServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	void gatewaySmokeTestEndpointsReturnEmptyCollections() throws Exception {
		mockMvc.perform(get("/api/drugs").param("search", "demo"))
				.andExpect(status().isOk())
				.andExpect(content().json("[]"));

		mockMvc.perform(get("/api/categories"))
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
	void drugCrudPersistsAndReturnsTheReferenceUsedByStock() throws Exception {
		MvcResult created = mockMvc.perform(post("/api/drugs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"brandName":"Paracetamol Test","dci":"Paracetamol","form":"tablet",
								"dosage":"500 mg","laboratory":"Demo Lab","requiresPrescription":false,
								"price":4.500,"categoryId":23}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.status").value("AVAILABLE"))
				.andReturn();
		String id = created.getResponse().getHeader("Location");
		id = id.substring(id.lastIndexOf('/') + 1);

		mockMvc.perform(get("/api/drugs/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.brandName").value("Paracetamol Test"));

		mockMvc.perform(put("/api/drugs/{id}", id)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"brandName":"Paracetamol Fort","dci":"Paracetamol","form":"tablet",
								"dosage":"500 mg","laboratory":"Demo Lab","requiresPrescription":false,
								"price":5.000,"status":"AVAILABLE","categoryId":23}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.price").value(5.0));

		mockMvc.perform(get("/api/drugs").param("search", "Fort").param("category", "23"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].brandName").value("Paracetamol Fort"));

		mockMvc.perform(delete("/api/drugs/{id}", id))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/drugs/{id}", id))
				.andExpect(status().isNotFound());
	}
}
