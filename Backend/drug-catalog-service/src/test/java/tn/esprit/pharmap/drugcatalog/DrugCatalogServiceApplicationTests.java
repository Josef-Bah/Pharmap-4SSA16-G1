package tn.esprit.pharmap.drugcatalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
}
