package tn.esprit.pharmap.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import tn.esprit.pharmap.loadbalancer.DrugCatalogZonePreferenceConfig;
import tn.esprit.pharmap.loadbalancer.PharmacyLoadBalancerConfig;

@SpringBootApplication
@EnableDiscoveryClient
@LoadBalancerClients({
		@LoadBalancerClient(name = "pharmacy-service", configuration = PharmacyLoadBalancerConfig.class),
		@LoadBalancerClient(name = "drug-catalog-service", configuration = DrugCatalogZonePreferenceConfig.class)
})
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

}
