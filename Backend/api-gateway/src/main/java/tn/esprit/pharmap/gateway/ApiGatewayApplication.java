package tn.esprit.pharmap.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import tn.esprit.pharmap.lbconfig.PharmacyLeastActiveLoadBalancerConfiguration;
import tn.esprit.pharmap.lbconfig.StockRandomLoadBalancerConfiguration;

@SpringBootApplication
@LoadBalancerClients({
		@LoadBalancerClient(name = "stock-service", configuration = StockRandomLoadBalancerConfiguration.class),
		@LoadBalancerClient(name = "pharmacy-service", configuration = PharmacyLeastActiveLoadBalancerConfiguration.class)
})
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

}
