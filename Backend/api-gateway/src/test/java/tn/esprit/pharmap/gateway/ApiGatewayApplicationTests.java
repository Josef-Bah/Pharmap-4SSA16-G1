package tn.esprit.pharmap.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RoundRobinLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ZonePreferenceServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.pharmap.gateway.controller.PharmacyFallbackController;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class ApiGatewayApplicationTests {

	@Autowired
	private RouteDefinitionLocator routeDefinitionLocator;

	@Autowired
	private RouteLocator routeLocator;

	@Autowired
	private LoadBalancerClientFactory loadBalancerClientFactory;

	@Test
	void contextLoads() {
	}

	@Test
	void routesServicesThroughEurekaAndAddsPharmacyFallback() {
		List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions()
				.collectList()
				.block(Duration.ofSeconds(5));
		assertNotNull(routes);

		for (String serviceId : List.of(
				"pharmacy-service",
				"drug-catalog-service",
				"stock-service",
				"prescription-service",
				"reservation-service",
				"notification-service")) {
			RouteDefinition route = routes.stream()
					.filter(candidate -> candidate.getId().equals(serviceId))
					.findFirst()
					.orElseThrow(() -> new AssertionError("Missing route for " + serviceId));
			assertEquals("lb://" + serviceId, route.getUri().toString());
		}

		RouteDefinition pharmacyRoute = routes.stream()
				.filter(route -> route.getId().equals("pharmacy-service"))
				.findFirst()
				.orElseThrow();
		assertTrue(pharmacyRoute.getFilters().stream().anyMatch(filter ->
				filter.getName().equals("CircuitBreaker")
						&& "forward:/fallback/pharmacy".equals(filter.getArgs().get("fallbackUri"))));

		List<Route> activeRoutes = routeLocator.getRoutes()
				.collectList()
				.block(Duration.ofSeconds(5));
		assertNotNull(activeRoutes);
		assertTrue(activeRoutes.stream().anyMatch(route -> route.getId().equals("pharmacy-service")));
	}

	@Test
	void pharmacyFallbackReturnsServiceUnavailableMessage() {
		var response = new PharmacyFallbackController().pharmacyFallback();

		assertEquals(503, response.getStatusCode().value());
		assertEquals(
				"Service Pharmacy temporairement indisponible",
				response.getBody().get("message"));
	}

	@Test
	void appliesRandomOnlyToPharmacyAndZonePreferenceToDrugCatalog() {
		ReactorLoadBalancer<?> pharmacyLoadBalancer = loadBalancerClientFactory.getInstance(
				"pharmacy-service", ReactorLoadBalancer.class);
		assertTrue(pharmacyLoadBalancer instanceof RandomLoadBalancer);

		ServiceInstanceListSupplier drugCatalogSupplier = loadBalancerClientFactory.getInstance(
				"drug-catalog-service", ServiceInstanceListSupplier.class);
		assertTrue(drugCatalogSupplier instanceof ZonePreferenceServiceInstanceListSupplier);

		ReactorLoadBalancer<?> stockLoadBalancer = loadBalancerClientFactory.getInstance(
				"stock-service", ReactorLoadBalancer.class);
		assertTrue(stockLoadBalancer instanceof RoundRobinLoadBalancer);
	}
}
