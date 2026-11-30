package tn.esprit.pharmap.stock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StockServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	void openApiUsesRelativeServerUrlForGatewayRequests() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"url\":\"/\"")));
	}

	@Test
	void actuatorExposesHealthInfoAndMetricsWithoutSensitiveEndpoints() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"status\":\"UP\"")))
				.andExpect(content().string(containsString("\"components\"")))
				.andExpect(content().string(containsString("\"db\"")));

		mockMvc.perform(get("/actuator/info"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Stock Service")))
				.andExpect(content().string(containsString("Mohamed Rayen Souayah")));

		mockMvc.perform(get("/actuator/metrics"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("jvm.memory.used")));

		mockMvc.perform(get("/actuator/metrics/jvm.memory.used"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"name\":\"jvm.memory.used\"")));

		mockMvc.perform(get("/actuator/metrics/http.server.requests"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"name\":\"http.server.requests\"")));

		mockMvc.perform(get("/actuator"))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("\"health\""),
						containsString("\"info\""),
						containsString("\"metrics\""),
						not(containsString("\"env\"")))));
	}
}
