package tn.esprit.pharmap.prescription.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import tn.esprit.pharmap.prescription.security.TokenRelay;

/**
 * Propage le jeton dans les appels synchrones : chaque requête OpenFeign (drug-catalog, pharmacy, stock)
 * repart avec le jeton de l'utilisateur. Sans cela, un service sécurisé répondrait 401.
 */
@Configuration
public class FeignAuthConfig {

    @Bean
    RequestInterceptor bearerTokenInterceptor() {
        return request -> TokenRelay.currentAuthorization()
                .ifPresent(authorization -> request.header(HttpHeaders.AUTHORIZATION, authorization));
    }
}
