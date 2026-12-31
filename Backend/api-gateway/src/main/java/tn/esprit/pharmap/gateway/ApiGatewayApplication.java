package tn.esprit.pharmap.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import tn.esprit.pharmap.loadbalancer.DrugCatalogRandomLoadBalancerConfiguration;
import tn.esprit.pharmap.loadbalancer.PharmacyPriorityLoadBalancerConfiguration;

@SpringBootApplication
@LoadBalancerClients({
		@LoadBalancerClient(name = "drug-catalog-service", configuration = DrugCatalogRandomLoadBalancerConfiguration.class),
		@LoadBalancerClient(name = "pharmacy-service", configuration = PharmacyPriorityLoadBalancerConfiguration.class)
})
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

}
