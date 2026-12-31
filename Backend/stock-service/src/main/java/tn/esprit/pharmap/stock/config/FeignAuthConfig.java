package tn.esprit.pharmap.stock.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import tn.esprit.pharmap.stock.security.BearerTokens;

/**
 * Appels synchrones : ajoute le jeton de l'utilisateur à chaque requête OpenFeign, pour que
 * pharmacy-service et drug-catalog-service sachent au nom de qui l'appel est fait.
 */
@Configuration
public class FeignAuthConfig {

    @Bean
    RequestInterceptor bearerTokenInterceptor() {
        return request -> BearerTokens.current()
                .ifPresent(token -> request.header(HttpHeaders.AUTHORIZATION, BearerTokens.PREFIX + token));
    }
}
