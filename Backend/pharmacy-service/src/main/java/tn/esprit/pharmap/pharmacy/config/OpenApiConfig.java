package tn.esprit.pharmap.pharmacy.config;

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
        return openApi -> openApi.setServers(List.of(
                new Server().url(gatewayUrl).description("Via API Gateway")));
    }
}