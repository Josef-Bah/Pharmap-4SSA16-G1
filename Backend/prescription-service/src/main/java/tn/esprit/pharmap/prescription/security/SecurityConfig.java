package tn.esprit.pharmap.prescription.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * prescription-service est un « resource server » OAuth2 : il valide lui-même le jeton Keycloak de chaque requête
 * (signature, expiration, claim iss), même si la Gateway l'a déjà fait.
 * <p>
 * Ici on vérifie le <em>rôle</em>. L'appartenance (mon ordonnance, ma pharmacie) est vérifiée par
 * {@link PrescriptionAccess}, car elle dépend de l'ordonnance demandée.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String PATIENT = "PATIENT";
    static final String PHARMACIST = "PHARMACIST";
    static final String ADMIN = "ADMIN";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorHandler errors) throws Exception {
        return http
                // ni session ni cookie : le jeton est envoyé explicitement, l'attaque CSRF ne s'applique pas
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // patient
                        .requestMatchers(HttpMethod.POST, "/api/prescriptions").hasRole(PATIENT)
                        .requestMatchers(HttpMethod.GET, "/api/prescriptions/me").hasRole(PATIENT)
                        .requestMatchers(HttpMethod.DELETE, "/api/prescriptions/*").hasRole(PATIENT)
                        // pharmacien
                        .requestMatchers(HttpMethod.GET, "/api/prescriptions/pharmacy/*").hasAnyRole(PHARMACIST, ADMIN)
                        .requestMatchers(HttpMethod.PATCH, "/api/prescriptions/*/validate", "/api/prescriptions/*/reject")
                        .hasAnyRole(PHARMACIST, ADMIN)
                        // lectures d'une ordonnance : tout utilisateur connecté, puis contrôle d'appartenance
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .build();
    }

    static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        return converter;
    }
}
