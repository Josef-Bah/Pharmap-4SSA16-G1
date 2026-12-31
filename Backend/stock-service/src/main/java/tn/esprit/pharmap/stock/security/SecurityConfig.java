package tn.esprit.pharmap.stock.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * stock-service est un « resource server » OAuth2 : il vérifie lui-même le jeton Keycloak de chaque
 * requête (signature, expiration, claim {@code iss}), même si l'API Gateway l'a déjà fait.
 * <p>
 * Les rôles sont contrôlés ici. Le contrôle « un pharmacien ne gère que sa pharmacie » est fait
 * sur les méthodes du contrôleur, voir {@link StockAccess}.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    static final String PHARMACIST = "PHARMACIST";
    static final String ADMIN = "ADMIN";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorHandler errors) throws Exception {
        http
                // API sans session ni cookie : le jeton est envoyé explicitement, CSRF ne s'applique pas
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Seuls health, info et metrics sont exposés (application.yml)
                        .requestMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Public : trouver un médicament et vérifier une quantité
                        .requestMatchers(HttpMethod.GET, "/api/stocks").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/stocks/check-availability").permitAll()
                        // Réservation : tout utilisateur connecté
                        .requestMatchers(HttpMethod.POST, "/api/stocks/hold", "/api/stocks/release").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/stocks/**").hasRole(ADMIN)
                        .requestMatchers("/api/stocks/**").hasAnyRole(PHARMACIST, ADMIN)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors));
        return http.build();
    }

    /** Partagé avec le listener RabbitMQ : un jeton donne les mêmes droits par HTTP et par message. */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        converter.setPrincipalClaimName("preferred_username");
        return converter;
    }
}
