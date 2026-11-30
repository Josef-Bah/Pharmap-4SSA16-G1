package tn.esprit.pharmap.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

@SpringBootTest
@ActiveProfiles("test")
class ApiGatewayApplicationTests {

	@Autowired
	private RouteLocator routeLocator;

	@Autowired
	private RouteDefinitionLocator routeDefinitionLocator;

	@Test
	void contextLoads() {
	}

	@Test
	void rootRedirectsToUnifiedSwaggerPortal() {
		ResponseEntity<Void> response = new GatewayHomeController().redirectToSwagger();

		assertEquals(HttpStatus.FOUND, response.getStatusCode());
		assertEquals(URI.create("/swagger-ui.html"), response.getHeaders().getLocation());
	}

	@Test
	void routesBusinessApisAndOpenApiThroughEureka() {
		List<Route> routes = routeLocator.getRoutes().collectList().blockOptional()
				.orElseThrow(() -> new AssertionError("Gateway routes were not loaded"));
		Set<String> routeIds = routes.stream()
				.map(Route::getId)
				.collect(java.util.stream.Collectors.toSet());

		Set<String> expectedRoutes = Set.of(
				"pharmacy-service",
				"drug-catalog-service",
				"stock-service",
				"prescription-service",
				"reservation-service",
				"notification-service",
				"pharmacy-openapi",
				"drug-catalog-openapi",
				"stock-openapi",
				"prescription-openapi",
				"reservation-openapi",
				"notification-openapi");
		assertTrue(routeIds.containsAll(expectedRoutes), () -> "Loaded routes: " + routeIds);

		Route stockRoute = routes.stream()
				.filter(route -> route.getId().equals("stock-service"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Stock route was not loaded"));
		assertEquals(URI.create("lb://stock-service"), stockRoute.getUri());
		assertFalse(stockRoute.getFilters().isEmpty());

		List<RouteDefinition> routeDefinitions = routeDefinitionLocator.getRouteDefinitions()
				.collectList()
				.blockOptional()
				.orElseThrow(() -> new AssertionError("Gateway route definitions were not loaded"));
		RouteDefinition stockDefinition = routeDefinitions.stream()
				.filter(route -> route.getId().equals("stock-service"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Stock route definition was not loaded"));
		assertTrue(stockDefinition.getFilters().stream()
				.anyMatch(filter -> filter.getName().equals("CircuitBreaker")));
	}
}
