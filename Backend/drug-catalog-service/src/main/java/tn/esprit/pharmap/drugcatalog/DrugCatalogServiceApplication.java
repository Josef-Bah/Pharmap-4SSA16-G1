package tn.esprit.pharmap.drugcatalog;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@OpenAPIDefinition(servers = @Server(url = "/"))
public class DrugCatalogServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(DrugCatalogServiceApplication.class, args);
	}

}
