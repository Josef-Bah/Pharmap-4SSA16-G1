package tn.esprit.pharmap.drugcatalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.servers.Server;

@SpringBootApplication
@OpenAPIDefinition(servers = @Server(url = "/", description = "Current API origin"))
@EnableDiscoveryClient   // registers with Eureka
@EnableFeignClients      // enables inter-service HTTP calls via Feign
@EnableScheduling
public class DrugCatalogServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DrugCatalogServiceApplication.class, args);
    }
}
