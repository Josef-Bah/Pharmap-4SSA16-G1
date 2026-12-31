package tn.esprit.pharmap.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultRequest;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import tn.esprit.pharmap.loadbalancer.PriorityServiceInstanceLoadBalancer;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@AutoConfigureWebTestClient
@SpringBootTest(properties = {
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false"
})
class ApiGatewayApplicationTests {

	@Autowired
	private RouteDefinitionLocator routeDefinitionLocator;

	@Autowired
	private LoadBalancerClientFactory loadBalancerClientFactory;

	@Autowired
	private WebTestClient webTestClient;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	private List<RouteDefinition> routes;

	@BeforeEach
	void loadRoutes() {
		routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
	}

	@Test
	void contextLoads() {
	}

	@Test
	void apiRoutesRequireAnAuthenticatedBearerToken() {
		webTestClient.get()
				.uri("/api/drugs")
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void personalNotificationRoutesRequireTheUserRole() {
		webTestClient.mutateWith(mockJwt()
						.authorities(new SimpleGrantedAuthority("ROLE_PHARMACIST")))
				.get()
				.uri("/api/notifications/me")
				.exchange()
				.expectStatus().isForbidden();
	}

	@Test
	void keycloakRealmRolesBecomeSpringAuthorities() {
		Jwt jwt = Jwt.withTokenValue("test-token")
				.header("alg", "none")
				.subject("pharmap-admin")
				.claim("realm_access", Map.of("roles", List.of("USER", "PHARMACIST", "ADMIN")))
				.build();

		assertThat(jwtAuthenticationConverter.convert(jwt).getAuthorities())
				.extracting("authority")
				.contains("ROLE_USER", "ROLE_PHARMACIST", "ROLE_ADMIN");
	}

	@Test
	void allServiceAndOpenApiRoutesAreConfigured() {
		assertThat(routes)
				.extracting(RouteDefinition::getId)
				.containsExactlyInAnyOrder(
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
						"notification-openapi"
				);
	}

	@Test
	void drugCatalogRouteUsesCircuitBreakerFallback() {
		RouteDefinition route = routes.stream()
				.filter(candidate -> candidate.getId().equals("drug-catalog-service"))
				.findFirst()
				.orElseThrow();

		assertThat(route.getFilters())
				.anySatisfy(filter -> {
					assertThat(filter.getName()).isEqualTo("CircuitBreaker");
					assertThat(filter.getArgs())
							.containsEntry("name", "drugCatalogCircuitBreaker")
							.containsEntry("fallbackUri", "forward:/fallback/drug-catalog");
				});
	}

	@Test
	void loadBalancingStrategiesAreScopedToTheirServices() {
		ReactorServiceInstanceLoadBalancer drugCatalogLoadBalancer =
				loadBalancerClientFactory.getInstance(
						"drug-catalog-service",
						ReactorServiceInstanceLoadBalancer.class
				);
		assertThat(drugCatalogLoadBalancer).isInstanceOf(RandomLoadBalancer.class);

		ReactorServiceInstanceLoadBalancer pharmacyLoadBalancer =
				loadBalancerClientFactory.getInstance(
						"pharmacy-service",
						ReactorServiceInstanceLoadBalancer.class
				);
		assertThat(pharmacyLoadBalancer).isInstanceOf(PriorityServiceInstanceLoadBalancer.class);
	}

	@Test
	void pharmacyPriorityLoadBalancerSelectsTheLowestPriorityInstanceDeterministically() {
		ServiceInstance preferred = new DefaultServiceInstance(
				"pharmacy-8081", "pharmacy-service", "localhost", 8081, false,
				Map.of("priority", "10")
		);
		ServiceInstance secondary = new DefaultServiceInstance(
				"pharmacy-8091", "pharmacy-service", "localhost", 8091, false,
				Map.of("priority", "20")
		);
		ServiceInstanceListSupplier supplier = new ServiceInstanceListSupplier() {
			@Override
			public String getServiceId() {
				return "pharmacy-service";
			}

			@Override
			public Flux<List<ServiceInstance>> get() {
				return Flux.just(List.of(secondary, preferred));
			}
		};
		DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
		beanFactory.registerSingleton("testServiceInstanceListSupplier", supplier);
		ObjectProvider<ServiceInstanceListSupplier> supplierProvider =
				beanFactory.getBeanProvider(ServiceInstanceListSupplier.class);

		Response<ServiceInstance> response = new PriorityServiceInstanceLoadBalancer(supplierProvider)
				.choose(new DefaultRequest<>())
				.block();

		assertThat(response).isNotNull();
		assertThat(response.getServer()).isSameAs(preferred);
	}

}
