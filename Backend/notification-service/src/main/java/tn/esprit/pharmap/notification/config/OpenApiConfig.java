package tn.esprit.pharmap.notification.config;

import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Force Swagger à envoyer les requêtes "Try it out" vers l'API Gateway (8085).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer gatewayServerCustomizer(
            @Value("${GATEWAY_URL:http://localhost:8085}") String gatewayUrl) {
        return openApi -> {
            openApi.setServers(List.of(new Server().url(gatewayUrl).description("Via API Gateway")));
            // Bouton « Authorize » : coller un jeton Keycloak
            openApi.getComponents().addSecuritySchemes("keycloak",
                    new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"));
            openApi.addSecurityItem(new SecurityRequirement().addList("keycloak"));
        };
    }
}