package tn.esprit.pharmap.prescription.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** Documentation OpenAPI (Swagger UI : /swagger-ui.html, aussi agrégée par l'API Gateway). */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI prescriptionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Pharmap · prescription-service")
                        .version("1.0.0")
                        .description("MS4 · Ordonnances : dépôt par le patient, validation ou rejet par le pharmacien, "
                                + "couverture des réservations, devis, génériques moins chers et disponibilité "
                                + "(OpenFeign → drug-catalog, pharmacy, stock) ; événements prescription.* sur RabbitMQ.")
                        .contact(new Contact().name("Mohamed Dhia Rached").email("mohameddhia.rached@esprit.tn")))
                // bouton « Authorize » : coller un jeton Keycloak
                .components(new Components().addSecuritySchemes("keycloak",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"))
                // URL relative : fonctionne en direct (8084) comme derrière la Gateway (8080)
                .servers(List.of(new Server().url("/")));
    }
}
